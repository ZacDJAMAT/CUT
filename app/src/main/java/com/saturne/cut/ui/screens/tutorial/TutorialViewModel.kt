package com.saturne.cut.ui.screens.tutorial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.domain.tutorial.AppSignal
import com.saturne.cut.domain.tutorial.BattleSignal
import com.saturne.cut.domain.tutorial.ShellSignal
import com.saturne.cut.domain.tutorial.ShellTab
import com.saturne.cut.domain.tutorial.TutorialAction
import com.saturne.cut.domain.tutorial.TutorialEvent
import com.saturne.cut.domain.tutorial.TutorialFocus
import com.saturne.cut.domain.tutorial.TutorialMachine
import com.saturne.cut.domain.tutorial.TutorialMatch
import com.saturne.cut.domain.tutorial.TutorialMode
import com.saturne.cut.domain.tutorial.TutorialPart
import com.saturne.cut.domain.tutorial.TutorialProgress
import com.saturne.cut.domain.tutorial.TutorialStage
import com.saturne.cut.domain.tutorial.TutorialStageStore
import com.saturne.cut.domain.tutorial.TutorialStep
import com.saturne.cut.ui.screens.battle.BattleViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Tutoriel de l'app, à la portée de la session : les packs de bienvenue (onglet Boosters), la partie scriptée (onglet
 * Combat) et la page DECK (partie 2) le partagent.
 * Toute la logique est dans [TutorialMachine] ; ce ViewModel lui transmet les événements, garde l'avancement (premier
 * lancement seulement : une relance ne recule jamais l'avancement enregistré) et publie un état d'affichage.
 * Il ne touche jamais au combat ni au deck : il n'en reçoit que des signaux.
 */
class TutorialViewModel(
    private val store: TutorialStageStore,
    private val machine: TutorialMachine = TutorialMachine(),
    private val newBattle: () -> BattleViewModel = ::tutorialBattle,
) : ViewModel() {
    private var progress: TutorialProgress? = null
    private var run = 0
    private var savedStage: TutorialStage = store.stage

    private val _uiState = MutableStateFlow(TutorialUiState())
    val uiState: StateFlow<TutorialUiState> = _uiState.asStateFlow()

    /**
     * Le combat de la partie scriptée vit ici, pas dans l'activité ni dans la composition : créé à l'entrée dans la
     * partie, vidé (et remis à null) dès qu'elle est finie, passée ou relancée. L'écran ne le crée jamais : une
     * recomposition tardive ne peut donc pas en ressusciter un. Il survit à la recréation de l'activité.
     */
    private val battleStore = ViewModelStore()
    private val _battle = MutableStateFlow<BattleViewModel?>(null)
    val battle: StateFlow<BattleViewModel?> = _battle.asStateFlow()
    /** Réglage « réduire les animations » transmis par l'écran ; appliqué aussi au combat créé plus tard. */
    private var motion = true

    /** Onglet affiché et packs de bienvenue ouverts : gardés hors tutoriel, pour juger d'emblée celui qui démarre. */
    private var shell = ShellSignal(tab = null, starterPacksOpened = 0)

    /** L'app est prête (session ouverte) : lance le premier tutoriel s'il n'est pas fini. Sans effet pendant un tutoriel. */
    fun onAppReady() {
        if (progress != null) return
        start(TutorialMode.FIRST_RUN)
    }

    /** Onglet affiché par la coque. */
    fun onTabOpened(tab: ShellTab) = onShell(shell.copy(tab = tab))

    /** Les cartes du dernier pack de bienvenue sont parties dans la collection. */
    fun onStarterPacksOpened() = onShell(shell.copy(starterPacksOpened = StarterPacks.COUNT))

    private fun onShell(next: ShellSignal) {
        if (next == shell) return
        shell = next
        send(TutorialEvent.Shell(next))
    }

    /**
     * « Revoir le tutoriel » : tout est rejoué depuis la partie scriptée (jamais les packs), avec « Passer ». Tant que le premier tutoriel n'est pas
     * fini, c'est lui qui reprend, là où l'avancement enregistré le permet.
     */
    fun onReplayRequested() {
        if (savedStage != TutorialStage.DONE) onAppReady() else start(TutorialMode.REPLAY)
    }

    /** Réglage système des animations : il ne change que la présentation du combat, jamais son tirage. */
    fun setMotionEnabled(enabled: Boolean) {
        motion = enabled
        _battle.value?.setMotionEnabled(enabled)
    }

    fun onNarrationDone() = send(TutorialEvent.NarrationDone)

    /** « Passer » : au premier lancement, mène de la partie scriptée à la partie 2, et reste sans effet ensuite. */
    fun onSkip() = send(TutorialEvent.Skip)

    /** Action jouée sur le plateau (déjà filtrée par [allows]). */
    fun onPerformed(action: TutorialAction) = send(TutorialEvent.Performed(action))

    fun onBattleSignal(signal: BattleSignal) = send(TutorialEvent.Battle(signal))

    fun onAppSignal(signal: AppSignal) = send(TutorialEvent.App(signal))

    /** L'action est-elle permise maintenant ? Faux hors d'un tutoriel. */
    fun allows(action: TutorialAction): Boolean = progress?.let { machine.allows(it, action) } == true

    private fun start(mode: TutorialMode) {
        val started = machine.start(mode, savedStage) ?: return
        run++
        dropBattle()
        // Packs coupés lors d'un lancement précédent : leurs cartes sont déjà dans la collection
        shell = shell.copy(starterPacksOpened = maxOf(shell.starterPacksOpened, store.starterPacksOpened))
        apply(machine.reduce(started, TutorialEvent.Shell(shell)))
    }

    private fun send(event: TutorialEvent) {
        val current = progress ?: return
        val next = machine.reduce(current, event)
        if (next != current) apply(next)
    }

    private fun apply(next: TutorialProgress) {
        save(next)
        progress = next.takeUnless { it.finished }
        // La partie est finie ou passée : son combat n'a plus de raison de rester en mémoire
        if (next.finished || machine.partOf(next) != TutorialPart.MATCH) dropBattle() else ensureBattle()
        _uiState.update { toUiState(next) }
    }

    /** Un seul combat à la fois, rangé dans la réserve pour que son nettoyage (coroutines) passe par `onCleared`. */
    private fun ensureBattle() {
        if (_battle.value != null) return
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = newBattle() as T
        }
        val created = ViewModelProvider(battleStore, factory)[BATTLE_KEY, BattleViewModel::class.java]
        // Le réglage des animations avant le départ, comme l'écran de combat ; la graine fixe le reste
        created.setMotionEnabled(motion)
        created.onNewGame(TutorialMatch.TUTORIAL_SEED)
        _battle.value = created
    }

    private fun dropBattle() {
        _battle.value = null
        battleStore.clear()
    }

    override fun onCleared() = dropBattle()

    /** Seul le premier lancement fait avancer l'avancement enregistré, et jamais à reculons. */
    private fun save(next: TutorialProgress) {
        if (next.mode != TutorialMode.FIRST_RUN) return
        val stage = machine.stageOf(next)
        if (stage.ordinal > savedStage.ordinal) {
            savedStage = stage
            store.stage = stage
        }
    }

    private fun toUiState(p: TutorialProgress): TutorialUiState {
        val scene = machine.sceneOf(p) ?: return TutorialUiState(run = run)
        val step = machine.stepOf(p)
        return TutorialUiState(
            active = true,
            mode = p.mode,
            part = scene.part,
            run = run,
            sceneNumber = machine.sceneNumberOf(p),
            sceneTitle = scene.title,
            line = machine.lineOf(p),
            lineKey = p.scene * LINE_KEY_STRIDE + p.step,
            focus = step?.focus ?: TutorialFocus.None,
            awaitsNarration = machine.awaitsNarration(p),
            // Une pause sur image dite après coup (animations réduites) fige aussi le plateau ; pendant le déroulé, l'état
            // « en résolution » qu'elle impose est déjà celui du combat
            freezeBoard = step is TutorialStep.Narrate || step is TutorialStep.HoldFrame && p.held,
            canSkip = machine.canSkip(p),
            expected = (step as? TutorialStep.Do)?.expected,
            advanceAllowed = machine.allows(p, TutorialAction.AdvanceFrame),
            tourGoal = (step as? TutorialStep.Await)?.condition,
        )
    }

    private companion object {
        const val BATTLE_KEY = "tutorial"
        /** Une scène compte bien moins d'étapes : la clé (scène, étape) reste unique. */
        const val LINE_KEY_STRIDE = 100
    }
}

/** Le combat du tutoriel : decks, salles et graine fixes, IA par défaut (aucun niveau, aucune source de decks). */
private fun tutorialBattle() =
    BattleViewModel(TutorialMatch.config, listOf(TutorialMatch.playerDeck, TutorialMatch.opponentDeck))
