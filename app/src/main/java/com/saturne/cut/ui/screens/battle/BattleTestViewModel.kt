package com.saturne.cut.ui.screens.battle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.fixtures.CardVisuals
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.CardDetailUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Écran de partie v1 : le joueur humain (camp A) affronte l'IA gloutonne (camp B) avec des decks réels et des salles à effet.
 * Toutes les règles restent dans le moteur ; ce ViewModel orchestre les tours et expose un état d'affichage immuable.
 * Les actions sont appelées depuis le thread principal ; seul le calcul d'un tour passe par [Dispatchers.Default].
 * Le rejeu (images successives du plateau) est piloté par l'écran, qui appelle [onReplayAdvance] après chaque pause.
 */
class BattleTestViewModel(
    private val config: BattleConfig = RealBattleConfig.WITH_ROOMS,
    private val decks: List<NamedDeck> = RealDecks.all,
) : ViewModel() {
    private val ai = GreedyAi()

    /** Textes du tutoriel alimentés par la configuration de partie (règles PROVISOIRES). */
    val tutorialText = TutorialText(config)

    private val _uiState = MutableStateFlow(BattleTestUiState())
    val uiState: StateFlow<BattleTestUiState> = _uiState.asStateFlow()

    private var seed: Long = Random.nextLong(1, 1_000_000)
    private var aiRandom: Random = Random(seed * 31 + 2)
    private var pending: List<PlaceCard> = emptyList()
    private var selectedId: Int? = null
    private var errorText: String? = null
    private var isResolving = false
    private var motionEnabled = true
    private var playerDeckId = decks.firstOrNull { it.id == "palier-1" }?.id ?: decks.first().id
    private var opponentDeckId = decks.firstOrNull { it.id == "courbe-complete" }?.id ?: decks.last().id
    /** Résolution en cours : annulée si on relance une partie, pour ne jamais appliquer un tour périmé. */
    private var resolveJob: Job? = null
    private var engineState: BattleState
    private var fullLog: List<String>
    private var replayFrames: List<ReplayFrame>? = null
    private var replayIndex = 0
    private var recap: TurnRecap? = null
    private var lastRecap: TurnRecap? = null
    private var endGameVisible = false
    private var detail: CardDetailUi? = null
    // Cache direct-mapped sans boxing : une collision recalcule simplement
    private val cacheKeys = IntArray(CACHE_SIZE) { -1 }
    private val cacheValues = BooleanArray(CACHE_SIZE)

    /** Affiches des deux decks, à précharger avant la partie (calculé quand un deck change). */
    private var posterPaths: List<String> = emptyList()
        get() {
            if (field.isEmpty()) {
                field = (deck(playerDeckId).cards + deck(opponentDeckId).cards)
                    .mapNotNull { CardVisuals.find(it.id)?.imagePath }.distinct()
            }
            return field
        }

    init {
        // Une seule création de partie (pas de newGame préalable jeté).
        val started = startGame()
        engineState = started.state
        fullLog = started.log
        publish()
    }

    private fun deck(id: String): NamedDeck = decks.first { it.id == id }

    private fun startGame(): BattleTurnRunner.Started =
        BattleTurnRunner.start(deck(playerDeckId).cards, deck(opponentDeckId).cards, config, seed)

    private val canAct: Boolean get() = !isResolving && engineState.phase == TurnPhase.PLANNING

    // --- Pose des cartes -------------------------------------------------------------------

    /** Touche sur une carte de la main : la sélectionne (ou la désélectionne). [cardId] = id d'affichage de la carte. */
    fun onSelectCard(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        if (!canAct) return
        selectedId = if (selectedId == id) null else id
        errorText = null
        publish()
    }

    /** Alternative au glisser : toucher une salle pose la carte sélectionnée. */
    fun onPlaceInRoom(roomIndex: Int) {
        if (!canAct) return
        val id = selectedId
        if (id == null) {
            errorText = "Choisissez une carte"
            publish()
            return
        }
        place(id, roomIndex)
    }

    /** Glisser-déposer : pose directement la carte glissée. */
    fun onDropCard(cardId: String, roomIndex: Int) {
        val id = cardId.toIntOrNull() ?: return
        if (!canAct) return
        place(id, roomIndex)
    }

    private fun place(id: Int, roomIndex: Int) {
        val candidate = pending + PlaceCard(id, roomIndex)
        val error = MoveValidator.validate(engineState, Side.A, TurnPlan(candidate), config)
        if (error == null) {
            pending = candidate
            selectedId = null
            errorText = null
        } else {
            errorText = BattleTurnRunner.describe(error)
        }
        publish()
    }

    /**
     * Test de légalité pour le survol pendant un glisser. Le résultat est mis en cache par (carte, salle) tant que la
     * situation (poses en attente, tour, résolution) ne change pas : aucune allocation sur les appels répétés.
     */
    fun canPlace(cardId: String, roomIndex: Int): Boolean {
        val id = cardId.toIntOrNull() ?: return false
        if (!canAct) return false
        val key = id * 16 + roomIndex
        val slot = key and (CACHE_SIZE - 1)
        if (cacheKeys[slot] == key) return cacheValues[slot]
        val ok = MoveValidator.validate(engineState, Side.A, TurnPlan(pending + PlaceCard(id, roomIndex)), config) == null
        cacheKeys[slot] = key
        cacheValues[slot] = ok
        return ok
    }

    /** Pourquoi la pose est refusée (texte du moteur), ou null si elle est possible. Appelé quand la salle survolée change. */
    fun placementProblem(cardId: String, roomIndex: Int): String? {
        val id = cardId.toIntOrNull() ?: return null
        if (!canAct) return null
        return MoveValidator.validate(engineState, Side.A, TurnPlan(pending + PlaceCard(id, roomIndex)), config)?.let(BattleTurnRunner::describe)
    }

    /** L'erreur affichée disparaît seule (l'écran appelle ceci après quelques secondes). */
    fun onClearError() { if (errorText != null) { errorText = null; publish() } }

    /** Vrai si le refus de cette pose mérite un retour (un message existe) : un manque d'énergie n'en a aucun. */
    fun refusalShowsFeedback(cardId: String, roomIndex: Int): Boolean = placementProblem(cardId, roomIndex) != null

    /** Dépôt refusé : explique pourquoi (salle pleine, etc.). Pas de message pour un manque d'énergie. */
    fun onInvalidPlacement(cardId: String, roomIndex: Int) {
        val id = cardId.toIntOrNull() ?: return
        val error = MoveValidator.validate(engineState, Side.A, TurnPlan(pending + PlaceCard(id, roomIndex)), config) ?: return
        errorText = BattleTurnRunner.describe(error)
        publish()
    }

    fun onUndo() {
        if (!canAct || pending.isEmpty()) return
        pending = pending.dropLast(1)
        selectedId = null
        errorText = null
        publish()
    }

    fun onUndoCard(cardId: String) {
        if (!canAct || pending.isEmpty()) return
        val id = cardId.toIntOrNull()
        pending = if (id != null) pending.filterNot { it.instanceId == id } else pending.dropLast(1)
        selectedId = null
        errorText = null
        publish()
    }

    // --- Fin de tour -----------------------------------------------------------------------

    fun onEndTurn() {
        if (!canAct) return
        isResolving = true
        errorText = null
        selectedId = null
        publish()
        val before = engineState
        val planA = TurnPlan(pending)
        val rnd = aiRandom
        val motion = motionEnabled
        resolveJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                when (val r = BattleTurnRunner.resolve(before, planA, ai, rnd, config)) {
                    is BattleTurnRunner.TurnOutcome.Done -> BattleTurnPresenter.prepare(r, config, motion)
                    is BattleTurnRunner.TurnOutcome.Failed -> r
                }
            }
            when (result) {
                is PreparedTurn -> applyPrepared(result)
                is BattleTurnRunner.TurnOutcome.Failed -> {
                    isResolving = false
                    errorText = result.message
                    publish()
                }
            }
        }
    }

    /** Applique un tour résolu : nouvel état du moteur, puis rejeu (si animations actives) ou récapitulatif direct. */
    internal fun applyPrepared(p: PreparedTurn) {
        engineState = p.outcome.state
        pending = emptyList()
        fullLog = fullLog + p.outcome.log
        recap = null
        lastRecap = p.recap
        if (p.frames.isNotEmpty()) {
            replayFrames = p.frames
            replayIndex = 0
            isResolving = true
            publish()
        } else {
            finishPresentation(openRecap = true)
        }
    }

    /** Appelé par l'écran après la pause d'une image : passe à la suivante, ou termine le rejeu. */
    fun onReplayAdvance() {
        val frames = replayFrames ?: return
        replayIndex++
        // Rejeu regardé en entier : le joueur vient de tout voir, pas de récapitulatif imposé (il reste au menu)
        if (replayIndex >= frames.size) finishPresentation(openRecap = false) else publish()
    }

    fun onSkipReplay() {
        if (replayFrames != null) finishPresentation(openRecap = true)
    }

    private fun finishPresentation(openRecap: Boolean) {
        replayFrames = null
        replayIndex = 0
        isResolving = false
        if (engineState.outcome != null) endGameVisible = true else if (openRecap) recap = lastRecap
        publish()
    }

    /** Réglage système « réduire les animations » : sans animation, pas de rejeu. */
    fun setMotionEnabled(enabled: Boolean) {
        motionEnabled = enabled
        if (!enabled) onSkipReplay()
    }

    // --- Panneaux --------------------------------------------------------------------------

    fun onDismissRecap() { recap = null; publish() }
    fun onShowRecap() { if (lastRecap != null && !isResolving) { recap = lastRecap; publish() } }
    fun onDismissEndGame() { endGameVisible = false; publish() }
    fun onShowEndGame() { if (engineState.outcome != null && !isResolving) { endGameVisible = true; publish() } }

    /** Toucher long sur une carte (main ou plateau) : ouvre sa fiche. */
    fun onShowDetail(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        detail = cardDetail(engineState, config, TurnPlan(pending), id)
        publish()
    }

    fun onDismissDetail() { detail = null; publish() }

    // --- Parties et decks ------------------------------------------------------------------

    fun onNewGame(newSeed: Long = Random.nextLong(1, 1_000_000)) {
        resolveJob?.cancel()
        resolveJob = null
        seed = newSeed
        aiRandom = Random(newSeed * 31 + 2)
        val started = startGame()
        engineState = started.state
        fullLog = started.log
        pending = emptyList()
        selectedId = null
        errorText = null
        isResolving = false
        replayFrames = null
        replayIndex = 0
        recap = null
        lastRecap = null
        endGameVisible = false
        detail = null
        publish()
    }

    /** « Rejouer » : même graine, donc mêmes salles, mêmes pioches et même IA. */
    fun onReplaySameSeed() = onNewGame(seed)

    /** Changer de deck relance la partie ; choisir le deck déjà actif ne fait rien. */
    fun onSelectPlayerDeck(id: String) {
        if (id == playerDeckId || decks.none { it.id == id }) return
        playerDeckId = id
        posterPaths = emptyList()
        onNewGame()
    }

    fun onSelectOpponentDeck(id: String) {
        if (id == opponentDeckId || decks.none { it.id == id }) return
        opponentDeckId = id
        posterPaths = emptyList()
        onNewGame()
    }

    private fun publish() {
        cacheKeys.fill(-1)
        val base = toUiState(engineState, TurnPlan(pending), config, fullLog, selectedId)
        val frames = replayFrames
        val frame = frames?.getOrNull(replayIndex)
        _uiState.value = base.copy(
            rooms = frame?.rooms ?: base.rooms,
            errorText = errorText,
            isResolving = isResolving,
            replay = frame?.let { ReplayUi(replayIndex, frames.size, it.caption, it.holdMillis) },
            recap = recap,
            hasRecap = lastRecap != null,
            endGameVisible = endGameVisible && frames == null,
            detail = detail,
            seed = seed,
            decks = decks.map { DeckOption(it.id, it.name) },
            playerDeckId = playerDeckId,
            opponentDeckId = opponentDeckId,
            playerName = deck(playerDeckId).name,
            opponentName = deck(opponentDeckId).name,
            posterPaths = posterPaths,
        )
    }

    private companion object { const val CACHE_SIZE = 64 }
}
