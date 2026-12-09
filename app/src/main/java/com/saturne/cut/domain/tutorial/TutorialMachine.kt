package com.saturne.cut.domain.tutorial

/** Ce qui fait avancer le tutoriel. */
sealed interface TutorialEvent {
    /** « Suite » sur le dictaphone. */
    data object NarrationDone : TutorialEvent
    data class Performed(val action: TutorialAction) : TutorialEvent
    data class Battle(val signal: BattleSignal) : TutorialEvent
    data class App(val signal: AppSignal) : TutorialEvent
    /** « Passer » : voir [TutorialMachine.canSkip]. */
    data object Skip : TutorialEvent
}

/**
 * Où en est le tutoriel : scène [scene], étape [step] (index dans le script). [held] : la pause sur image de l'étape
 * [TutorialStep.HoldFrame] est atteinte. [battle] et [app] : derniers états reçus, pour juger une étape dès qu'on y entre.
 */
data class TutorialProgress(
    val mode: TutorialMode,
    val scene: Int,
    val step: Int,
    val held: Boolean = false,
    val finished: Boolean = false,
    val battle: BattleSignal? = null,
    val app: AppSignal? = null,
)

/**
 * Réducteur pur du tutoriel : aucune horloge, aucun hasard, aucun accès à l'interface. Le script est injecté pour les tests.
 */
class TutorialMachine(private val scenes: List<TutorialScene> = TutorialScript.scenes) {

    /** Début d'un tutoriel : null si rien n'est à jouer (premier lancement déjà terminé). */
    fun start(mode: TutorialMode, stage: TutorialStage): TutorialProgress? {
        val first = when {
            mode == TutorialMode.REPLAY || stage == TutorialStage.NOT_STARTED -> 0
            stage == TutorialStage.MATCH_DONE -> scenes.indexOfFirst { it.part == TutorialPart.TOUR }
            else -> return null
        }
        if (first < 0) return null
        return settle(TutorialProgress(mode, first, 0))
    }

    fun sceneOf(progress: TutorialProgress): TutorialScene? = if (progress.finished) null else scenes.getOrNull(progress.scene)

    fun stepOf(progress: TutorialProgress): TutorialStep? = sceneOf(progress)?.stepsFor(progress.mode)?.getOrNull(progress.step)

    fun partOf(progress: TutorialProgress): TutorialPart = sceneOf(progress)?.part ?: TutorialPart.TOUR

    /** Avancement à enregistrer : la partie 1 finie donne MATCH_DONE, le tutoriel fini DONE. */
    fun stageOf(progress: TutorialProgress): TutorialStage = when {
        progress.finished -> TutorialStage.DONE
        partOf(progress) == TutorialPart.TOUR -> TutorialStage.MATCH_DONE
        else -> TutorialStage.NOT_STARTED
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
            step.line == TutorialLine.DECK_EDIT && isMet(TutorialCondition.AutoBuildUnavailable, progress) -> TutorialLine.DECK_MISSING_CARDS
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

    /** « Passer » : toujours en relance ; au premier lancement, seulement sur la partie scriptée (le deck est obligatoire). */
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

    /** Fait avancer tant que l'étape courante est déjà satisfaite par les derniers états connus. */
    private fun settle(progress: TutorialProgress): TutorialProgress {
        if (progress.finished) return progress
        return when (val step = stepOf(progress) ?: return progress) {
            is TutorialStep.Await -> {
                val skip = step.skipWhen?.let { isMet(it, progress) } == true
                if (skip || isMet(step.condition, progress)) advance(progress) else progress
            }
            is TutorialStep.HoldFrame -> {
                val battle = progress.battle
                when {
                    progress.held -> progress
                    battle?.frame != null && battle.resolving && step.match.matches(battle.frame) -> progress.copy(held = true)
                    // Image jamais vue (animations réduites) : l'explication est dite après coup, sur le plateau figé ; une
                    // pause qui attend un toucher sur l'image (intro de mythique) n'a plus rien à toucher et est sautée
                    battle != null && !battle.resolving && (battle.turn > step.day || battle.endGame) ->
                        if (step.byTouch) advance(progress) else progress.copy(held = true)
                    else -> progress
                }
            }
            else -> progress
        }
    }

    private fun isMet(condition: TutorialCondition, progress: TutorialProgress): Boolean {
        val battle = progress.battle
        val app = progress.app
        return when (condition) {
            is TutorialCondition.DayOpen -> battle != null && battle.turn >= condition.day && battle.announced && !battle.resolving && !battle.endGame
            TutorialCondition.EndGame -> battle?.endGame == true
            is TutorialCondition.PageOpened -> app?.cineClapPage == condition.page
            TutorialCondition.DeckReady -> app?.deckReady == true
            TutorialCondition.AutoBuildUnavailable -> app != null && !app.deckReady && !app.canAutoBuild && !app.autoBuilding
        }
    }
}
