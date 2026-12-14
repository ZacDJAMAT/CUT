package com.saturne.cut.domain.tutorial

/** Ce qui fait avancer le tutoriel. */
sealed interface TutorialEvent {
    /** « Suite » sur le dictaphone. */
    data object NarrationDone : TutorialEvent
    data class Performed(val action: TutorialAction) : TutorialEvent
    data class Battle(val signal: BattleSignal) : TutorialEvent
    data class App(val signal: AppSignal) : TutorialEvent
    data class Shell(val signal: ShellSignal) : TutorialEvent
    /** « Passer » : voir [TutorialMachine.canSkip]. */
    data object Skip : TutorialEvent
}

/**
 * Où en est le tutoriel : scène [scene], étape [step] (index dans le script). [held] : la pause sur image de l'étape
 * [TutorialStep.HoldFrame] est atteinte. [battle], [app] et [shell] : derniers états reçus, pour juger une étape dès qu'on y
 * entre.
 */
data class TutorialProgress(
    val mode: TutorialMode,
    val scene: Int,
    val step: Int,
    val held: Boolean = false,
    val finished: Boolean = false,
    val battle: BattleSignal? = null,
    val app: AppSignal? = null,
    val shell: ShellSignal? = null,
)

/**
 * Réducteur pur du tutoriel : aucune horloge, aucun hasard, aucun accès à l'interface. Le script est injecté pour les tests.
 */
class TutorialMachine(private val scenes: List<TutorialScene> = TutorialScript.scenes) {

    /**
     * Début d'un tutoriel : null si rien n'est à jouer (premier lancement déjà terminé). La relance commence à la partie
     * scriptée (jamais de packs). Packs finis : le joueur est renvoyé vers l'onglet Combat (dernière étape des packs), où la
     * partie scriptée recommence.
     */
    fun start(mode: TutorialMode, stage: TutorialStage): TutorialProgress? {
        val firstMatch = firstSceneOf(TutorialMode.REPLAY)
        if (mode == TutorialMode.REPLAY) return begin(mode, firstMatch)
        return when (stage) {
            TutorialStage.NOT_STARTED -> begin(mode, 0)
            TutorialStage.PACKS_DONE -> {
                val last = scenes.indexOfLast { it.part == TutorialPart.PACKS }
                if (last < 0) begin(mode, firstMatch) else begin(mode, last, scenes[last].steps.lastIndex)
            }
            TutorialStage.MATCH_DONE -> begin(mode, scenes.indexOfFirst { it.part == TutorialPart.TOUR })
            TutorialStage.DONE -> null
        }
    }

    /** Première scène jouée dans [mode] : la relance commence après les packs (partie scriptée, ou ce qui suit). */
    private fun firstSceneOf(mode: TutorialMode): Int = when (mode) {
        TutorialMode.FIRST_RUN -> 0
        TutorialMode.REPLAY -> scenes.indexOfFirst { it.part != TutorialPart.PACKS }
    }

    /**
     * Numéro affiché sur le dictaphone : compté depuis la première scène du mode, pour qu'une relance (sans packs)
     * commence à la scène 1 et non au numéro du script. 0 hors d'un tutoriel.
     */
    fun sceneNumberOf(progress: TutorialProgress): Int {
        val scene = sceneOf(progress) ?: return 0
        val first = scenes.getOrNull(firstSceneOf(progress.mode)) ?: return scene.number
        return scene.number - first.number + 1
    }

    private fun begin(mode: TutorialMode, scene: Int, step: Int = 0): TutorialProgress? =
        if (scene < 0) null else settle(TutorialProgress(mode, scene, step))

    fun sceneOf(progress: TutorialProgress): TutorialScene? = if (progress.finished) null else scenes.getOrNull(progress.scene)

    fun stepOf(progress: TutorialProgress): TutorialStep? = sceneOf(progress)?.stepsFor(progress.mode)?.getOrNull(progress.step)

    fun partOf(progress: TutorialProgress): TutorialPart = sceneOf(progress)?.part ?: TutorialPart.TOUR

    /** Avancement à enregistrer : les packs finis donnent PACKS_DONE, la partie 1 finie MATCH_DONE, le tutoriel fini DONE. */
    fun stageOf(progress: TutorialProgress): TutorialStage = if (progress.finished) TutorialStage.DONE else when (partOf(progress)) {
        TutorialPart.PACKS -> TutorialStage.NOT_STARTED
        TutorialPart.MATCH -> TutorialStage.PACKS_DONE
        TutorialPart.TOUR -> TutorialStage.MATCH_DONE
    }

    /**
     * Réplique à afficher ; null quand le dictaphone se tait (attente muette, pause sur image pas encore atteinte). Les
     * répliques qui dépendent du deck sont choisies sur son dernier état connu, à chaque signal : un état d'un instant
     * (fin de DECK AUTO pas encore vue partout) se corrige donc de lui-même.
     */
    fun lineOf(progress: TutorialProgress): TutorialLine? = when (val step = stepOf(progress)) {
        is TutorialStep.HoldFrame -> if (progress.held) step.line else null
        null -> null
        else -> when {
            // DECK AUTO ne peut rien faute de cartes : au lieu de « modifiez votre deck », comment en obtenir
            step.line == TutorialLine.DECK_EDIT && TutorialCondition.AutoBuildUnavailable.isMet(progress) -> TutorialLine.DECK_MISSING_CARDS
            // Deck pas prêt (cartes manquantes, ou relance qui ne touche pas au deck) : la fin n'affirme pas qu'il l'est
            step.line == TutorialLine.FINALE && progress.app?.deckReady == false -> TutorialLine.FINALE_REPLAY
            else -> step.line
        }
    }

    /** Vrai quand le dictaphone attend « Suite ». */
    fun awaitsNarration(progress: TutorialProgress): Boolean = when (val step = stepOf(progress)) {
        is TutorialStep.Narrate -> true
        is TutorialStep.HoldFrame -> progress.held && !step.byTouch
        else -> false
    }

    /** « Passer » : toujours en relance ; au premier lancement, seulement sur la partie scriptée (packs et deck obligatoires). */
    fun canSkip(progress: TutorialProgress): Boolean =
        progress.mode == TutorialMode.REPLAY || partOf(progress) == TutorialPart.MATCH

    /** « Faites-le pour moi » : seulement quand une action précise est attendue. */
    fun canDoForMe(progress: TutorialProgress): Boolean = stepOf(progress) is TutorialStep.Do

    /**
     * L'action [action] est-elle permise maintenant ? Sur une étape [TutorialStep.Do], seule l'action attendue l'est (et la
     * sélection de sa carte). Le passage d'image est retenu pendant une explication et libre ailleurs.
     */
    fun allows(progress: TutorialProgress, action: TutorialAction): Boolean {
        val step = stepOf(progress) ?: return false
        return when (action) {
            TutorialAction.AdvanceFrame -> when (step) {
                is TutorialStep.HoldFrame -> !progress.held || step.byTouch
                is TutorialStep.Narrate -> progress.battle?.resolving != true
                else -> true
            }
            is TutorialAction.Select -> step is TutorialStep.Do && (step.expected as? TutorialAction.Place)?.cardIndex == action.cardIndex
            else -> step is TutorialStep.Do && step.expected == action
        }
    }

    fun reduce(progress: TutorialProgress, event: TutorialEvent): TutorialProgress {
        if (progress.finished) return progress
        val step = stepOf(progress) ?: return progress
        return when (event) {
            TutorialEvent.Skip -> if (canSkip(progress)) skip(progress) else progress
            TutorialEvent.NarrationDone -> if (awaitsNarration(progress)) advance(progress) else progress
            is TutorialEvent.Performed -> when {
                step is TutorialStep.Do && step.expected == event.action -> advance(progress)
                step is TutorialStep.HoldFrame && step.byTouch && progress.held && event.action == TutorialAction.AdvanceFrame -> advance(progress)
                else -> progress
            }
            is TutorialEvent.Battle -> settle(progress.copy(battle = event.signal))
            is TutorialEvent.App -> settle(progress.copy(app = event.signal))
            is TutorialEvent.Shell -> settle(progress.copy(shell = event.signal))
        }
    }

    /** Relance : tout est passé. Premier lancement : la partie scriptée seule, la partie 2 commence. */
    private fun skip(progress: TutorialProgress): TutorialProgress {
        val tour = scenes.indexOfFirst { it.part == TutorialPart.TOUR }
        if (progress.mode == TutorialMode.REPLAY || tour < 0) return progress.copy(finished = true)
        return settle(progress.copy(scene = tour, step = 0, held = false, battle = null))
    }

    /** Étape suivante (ou scène suivante), puis jugement immédiat de la nouvelle étape. */
    private fun advance(progress: TutorialProgress): TutorialProgress {
        val steps = scenes[progress.scene].stepsFor(progress.mode)
        val next = if (progress.step + 1 < steps.size) {
            progress.copy(step = progress.step + 1)
        } else if (progress.scene + 1 < scenes.size) {
            val leavingMatch = scenes[progress.scene].part == TutorialPart.MATCH && scenes[progress.scene + 1].part == TutorialPart.TOUR
            // Le combat est fini : son dernier état ne doit plus rien valider
            progress.copy(scene = progress.scene + 1, step = 0, battle = if (leavingMatch) null else progress.battle)
        } else {
            return progress.copy(finished = true, held = false)
        }
        return settle(next.copy(held = false))
    }

    /**
     * Fait avancer tant que l'étape courante est déjà satisfaite par les derniers états connus. Une scène dont la condition
     * de saut est vraie est passée en entier (packs déjà ouverts par un ancien joueur).
     */
    private fun settle(progress: TutorialProgress): TutorialProgress {
        if (progress.finished) return progress
        val scene = sceneOf(progress) ?: return progress
        if (scene.skipWhen?.isMet(progress) == true) return advance(progress.copy(step = scene.stepsFor(progress.mode).lastIndex))
        return when (val step = stepOf(progress) ?: return progress) {
            is TutorialStep.Await -> {
                val skip = step.skipWhen?.isMet(progress) == true
                if (skip || step.condition.isMet(progress)) advance(progress) else progress
            }
            is TutorialStep.HoldFrame -> step.settle(progress) ?: advance(progress)
            else -> progress
        }
    }
}
