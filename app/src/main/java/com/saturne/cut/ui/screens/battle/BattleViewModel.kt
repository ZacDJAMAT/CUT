package com.saturne.cut.ui.screens.battle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.OpponentDeckSource
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.MythicTestDecks
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import com.saturne.cut.ui.screens.battle.devtools.RoomTestSetup
import com.saturne.cut.ui.screens.battle.online.IdleClock
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSession
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSetup
import com.saturne.cut.ui.screens.battle.online.OnlineResult
import com.saturne.cut.ui.screens.battle.online.OnlineResume
import com.saturne.cut.ui.screens.battle.online.RemoteOpponent
import com.saturne.cut.ui.screens.battle.online.restore
import com.saturne.cut.ui.screens.battle.sequence.AiOpponent
import com.saturne.cut.ui.screens.battle.sequence.BattleOpponent
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnPresenter
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner.seenBy
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
import com.saturne.cut.ui.screens.battle.sequence.LocalTurn
import com.saturne.cut.ui.screens.battle.sequence.PreparedTurn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.random.Random

/**
 * Écran de partie v1 : le joueur humain (camp A) affronte l'IA (camp B) avec des salles à effet. Contre un niveau choisi
 * ([prepareMatch]), l'IA et son deck sont ceux du niveau ; sinon (tests de salles, outils), l'IA gloutonne et un deck fourni.
 * Toutes les règles restent dans le moteur ; ce ViewModel orchestre les tours et expose un état d'affichage immuable.
 * Les actions sont appelées depuis le thread principal ; seul le calcul d'un tour passe par [Dispatchers.Default].
 * Le déroulé d'un tour (révélation, puis une salle après l'autre) est piloté par l'écran, qui appelle [onCombatAdvance] après chaque pause.
 */
class BattleViewModel(
    private val baseConfig: BattleConfig = RealBattleConfig.WITH_ROOMS,
    decks: List<NamedDeck> = RealDecks.all + MythicTestDecks.all,
    /** Contexte du tirage lancé par « Nouvelle partie » ; remplacé par les tests, qui n'ont pas de thread principal. */
    private val drawContext: CoroutineContext = EmptyCoroutineContext,
    /** Où l'IA réfléchit à son coup pendant le tour du joueur ; les tests y mettent un contexte sans fil dédié. */
    private val thinkContext: CoroutineContext = Dispatchers.Default,
    /** Multiplie les temps de réflexion des niveaux (1 : ceux du jeu) ; les tests le mettent à 0 pour ne pas attendre. */
    private val thinkingScale: Double = 1.0,
    /** Où les tours sont calculés et préparés ; les tests du jeu en ligne y mettent leur répartiteur à temps virtuel. */
    private val computeContext: CoroutineContext = Dispatchers.Default,
    /** Horloge de l'appareil, en millisecondes ; remplacée par les tests. */
    private val nowMillis: () -> Long = System::currentTimeMillis,
) : ViewModel() {

    /** Déroulé d'un tour à l'écran : une image du plateau après l'autre. */
    private data class Playback(val frames: List<CombatFrame>, val index: Int = 0) {
        val current: CombatFrame? get() = frames.getOrNull(index)
        /** L'image suivante ; null quand le déroulé est fini. */
        fun next(): Playback? = copy(index = index + 1).takeIf { it.index < frames.size }
    }

    /**
     * Ouverture d'un tour retenue pendant son annonce : la main et l'énergie affichées restent celles de [start] (avant la
     * pioche), puis les effets de salle de l'ouverture ([frames]) sont joués.
     */
    private class TurnOpening(val start: BattleState, val frames: List<CombatFrame>)

    // --- Adversaire ------------------------------------------------------------------------
    /** L'IA du camp B ; son niveau, null hors d'un niveau, vit dans [AiOpponent.level]. */
    private val ai = AiOpponent(
        scope = { viewModelScope },
        thinkContext = thinkContext,
        thinkingScale = thinkingScale,
        energyCap = { before -> if (roomTest?.unlimitedEnergy == true) baseConfig.energyAt(before.turn) else Int.MAX_VALUE },
        onWaiting = ::publish,
    )
    /** L'adversaire de la partie en cours : l'IA, ou un joueur distant pendant un match en ligne. */
    private var opponent: BattleOpponent = ai
    /** Match en ligne en cours ; null en solo. */
    private var online: OnlineBattleSession? = null
    /** Tour ouvert à la reprise du match en ligne (annonce et mise déjà passées) ; null pour une partie lancée ici. */
    private var resumedTurn: Int? = null
    /** Chrono du tour en ligne : le tour concerné (0 : aucun) et l'instant, à l'heure de l'appareil, où il a démarré. */
    private var clockTurn = 0
    private var clockStartMillis = 0L
    private var opponentSource: OpponentDeckSource? = null
    /** Deck tiré pour le niveau affronté. */
    private var levelDeck: NamedDeck? = null
    private var drawJob: Job? = null
    /** Force du deck adverse, d'après le deck du joueur ; celle du dernier match préparé. */
    private var deckSetting: OpponentDeckSetting = OpponentDeckSetting.EQUAL

    // --- Réglages et decks -----------------------------------------------------------------
    /** Réglages de la partie en cours : ceux de base, ou ceux d'une salle de test. */
    private var config: BattleConfig = baseConfig
    private var roomTest: RoomTestSetup? = null
    /** Decks fournis avec l'app. */
    private val builtIn: List<NamedDeck> = decks
    /** L'IA tire son deck parmi les 5 decks d'équilibrage ; à défaut, parmi les decks fournis. */
    private val aiDecks: List<NamedDeck> = decks.filter { deck -> RealDecks.all.any { it.id == deck.id } }.ifEmpty { decks }
    /** Tous les decks connus : ceux du joueur (voir [setPlayerDecks]), puis les decks fournis. */
    private var decks: List<NamedDeck> = decks
    /** Dernier deck choisi par le joueur dans l'écran des decks. */
    private var activePlayerDeck: String? = null
    private var playerDeckId = decks.first().id
    private var accountName: String? = null
    /** L'IA tire au hasard un des decks autres que celui du joueur à chaque nouvelle partie (voir [onNewGame]). */
    private var opponentDeckId = pickOpponentDeck(playerDeckId)
    private var deckOptions: List<DeckOption> = decks.map(::deckOptionOf)

    // --- Partie ----------------------------------------------------------------------------
    /** Numéro de la partie : change à chaque relance, même à graine identique. */
    private var gameId = 0
    private var seed: Long = Random.nextLong(1, 1_000_000)
    private var engineState: BattleState
    private var fullLog: List<String>
    /** Résolution en cours : annulée si on relance une partie, pour ne jamais appliquer un tour périmé. */
    private var resolveJob: Job? = null

    // --- Tour du joueur et présentation ----------------------------------------------------
    private var draft = TurnDraft()
    /** Carte gardée parmi les Rushes de ce tour : en ligne, elle voyage dans le coup. */
    private var rushesPick: Int? = null
    private var selectedId: Int? = null
    private var errorText: String? = null
    private var isResolving = false
    private var motionEnabled = true
    /** Null quand rien n'est retenu (animations réduites, partie finie, annonce passée). */
    private var opening: TurnOpening? = null
    private var playback: Playback? = null
    private var endGameVisible = false
    /** Vrai une fois la fin par forfait prise en compte : son panneau s'ouvre une seule fois, et se referme comme les autres. */
    private var forfeited = false
    private var detail: CardDetailUi? = null
    private val placementCache = PlacementCache()

    private val _uiState = MutableStateFlow(BattleUiState())
    val uiState: StateFlow<BattleUiState> = _uiState.asStateFlow()

    /** Affiches des deux decks, à précharger avant la partie (calculé quand un deck change). */
    private var posterPaths: List<String> = emptyList()
        get() {
            if (field.isEmpty()) {
                val (mine, theirs) = playedDecks()
                field = (mine.cards + theirs.cards)
                    .mapNotNull { CardVisuals.find(it.id)?.imagePath }.distinct()
            }
            return field
        }

    init {
        // Une seule création de partie (pas de newGame préalable jeté).
        val started = startGame()
        engineState = started.state
        fullLog = started.log
        opening = TurnOpening(started.opening, openingOf(started))
        publish()
    }

    private fun openingOf(started: BattleTurnRunner.Started): List<CombatFrame> =
        CombatSequenceBuilder.buildOpening(started.opening, started.state, started.events, config)

    private fun deck(id: String): NamedDeck = levelDeck?.takeIf { it.id == id } ?: decks.first { it.id == id }

    /** Un deck de l'IA au hasard, sauf [playerId] (le seul deck disponible s'il n'y en a pas d'autre). */
    private fun pickOpponentDeck(playerId: String): String = (aiDecks.filter { it.id != playerId }.ifEmpty { aiDecks }).random().id

    /** Decks joués (le mien, puis celui d'en face) : ceux du match en ligne, sinon ceux choisis. */
    private fun playedDecks(): Pair<NamedDeck, NamedDeck> =
        online?.setup?.let { it.myDeck to it.theirDeck } ?: (deck(playerDeckId) to deck(opponentDeckId))

    private fun startGame(): BattleTurnRunner.Started {
        val (mine, theirs) = playedDecks()
        return opponent.start(mine.cards, theirs.cards, config, seed)
    }

    private val canAct: Boolean
        get() = !isResolving && opening == null && engineState.phase == TurnPhase.PLANNING &&
            draft.choiceFor == null && engineState.playerA.rushes.isEmpty() && online?.isOver != true

    private fun isLegal(candidate: TurnDraft): Boolean =
        MoveValidator.validate(engineState, Side.A, candidate.plan(), config) == null

    // --- Pose des cartes -------------------------------------------------------------------

    /** Touche sur une carte de la main : la sélectionne (ou la désélectionne). [cardId] = id d'affichage de la carte. */
    fun onSelectCard(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        if (!canAct) return
        selectedId = if (selectedId == id) null else id
        errorText = null
        publish()
    }

    /** Alternative au glisser : toucher une salle pose la carte sélectionnée. Sans sélection, ou si la pose est refusée, rien ne se passe. */
    /** Inactivité du joueur en ligne : seuls ses gestes la remettent à zéro (voir [IdleClock]). */
    private var idle = IdleClock(nowMillis())

    /** Geste de jeu fait à la main (carte posée, déplacée, reprise, « ACTION ! ») : il prouve que le joueur est là. */
    private fun played() = idle.gesture(nowMillis())

    /** Le joueur appuie sur « ACTION ! » (un tour parti tout seul au bout du chrono ne passe pas par ici). */
    fun onActionPressed() {
        played()
        publish()
    }

    fun onPlaceInRoom(roomIndex: Int) {
        if (!canAct) return
        val id = selectedId ?: return
        place(id, roomIndex)
    }

    /** Glisser-déposer : pose la carte si elle est légale. Un dépôt refusé ne change rien. */
    fun onDropCard(cardId: String, roomIndex: Int, target: String? = null) {
        val id = cardId.toIntOrNull() ?: return
        if (!canAct) return
        place(id, roomIndex, target?.toIntOrNull())
    }

    /** Pose la carte si le moteur l'accepte ; un refus ne change rien (ni pose, ni message). */
    private fun place(id: Int, roomIndex: Int, replaces: Int? = null) {
        if (isOnBoard(id)) {
            played()
            move(id, roomIndex)
            return
        }
        val candidate = draft.withPlacement(PlaceCard(id, roomIndex, replaces))
        if (!isLegal(candidate)) return
        played()
        // Une carte à choix (Bandersnatch) ouvre son panneau de choix tout de suite
        val placed = engineState.playerA.hand.firstOrNull { it.instanceId == id }?.def as? FilmDef
        draft = if (placed?.ability == MythicAbility.CHOISIS_TON_HISTOIRE) candidate.copy(choiceFor = id) else candidate
        selectedId = null
        publish()
    }

    /** Une carte de votre camp déjà en salle : la « poser » ailleurs, c'est la déplacer. */
    private fun isOnBoard(id: Int) = engineState.rooms.any { room -> room.seatsA.any { it.card.instanceId == id } }

    private fun move(id: Int, roomIndex: Int) {
        val candidate = draft.withMove(MoveCard(id, roomIndex))
        if (!isLegal(candidate)) return
        draft = candidate
        selectedId = null
        publish()
    }

    /** Un déplacement annulé peut reprendre un siège : les dernières poses qui n'y tiennent plus sont retirées. */
    private fun dropUnfitting() {
        while (draft.placements.isNotEmpty() && !isLegal(draft)) draft = draft.withoutLastPlacement()
    }

    /** Rushes : garde la carte [cardId] ; refusé tant que le tour n'est pas ouvert à l'écran. */
    fun onChooseRushes(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        if (isResolving || opening != null) return
        val sink = ListSink()
        val next = BattleEngine.chooseRushes(engineState, Side.A, id, sink)
        if (next === engineState) return
        engineState = next
        rushesPick = id
        fullLog = fullLog + BattleLogFormatter.format(sink.events, BattleTurnRunner.namesOf(next))
        publish()
    }

    /** Réponse au dialogue « Choisis ton histoire » ; sans réponse (temps écoulé), les PV sont choisis. */
    fun onChooseStat(choice: StatChoice) {
        if (draft.choiceFor == null) return
        draft = draft.withChoice(choice)
        publish()
    }

    /**
     * Test de légalité pour le survol pendant un glisser. Le résultat est mis en cache par (carte, salle) tant que la
     * situation (poses en attente, tour, résolution) ne change pas : aucune allocation sur les appels répétés.
     */
    fun canPlace(cardId: String, roomIndex: Int, target: String? = null): Boolean {
        val id = cardId.toIntOrNull() ?: return false
        if (!canAct) return false
        // Une carte visée n'est évaluée qu'au changement de cible : pas de cache
        if (target != null) return isLegal(draft.withPlacement(PlaceCard(id, roomIndex, target.toIntOrNull())))
        return placementCache.getOrPut(id, roomIndex) {
            isLegal(if (isOnBoard(id)) draft.withMove(MoveCard(id, roomIndex)) else draft.withPlacement(PlaceCard(id, roomIndex)))
        }
    }

    /** L'erreur affichée disparaît seule (l'écran appelle ceci après quelques secondes). */
    fun onClearError() {
        if (errorText == null) return
        errorText = null
        publish()
    }

    fun onUndo() {
        if (!canAct || draft.isEmpty) return
        draft = if (draft.placements.isEmpty()) draft.withoutLastMove() else draft.withoutLastPlacement()
        selectedId = null
        errorText = null
        publish()
    }

    fun onUndoCard(cardId: String) {
        val id = cardId.toIntOrNull()
        if (canAct && id != null && draft.moves.any { it.instanceId == id }) {
            played()
            draft = draft.withoutMove(id)
            dropUnfitting()
            selectedId = null
            publish()
            return
        }
        if (!canAct || draft.placements.isEmpty()) return
        played()
        draft = if (id != null) draft.withoutPlacement(id) else draft.withoutLastPlacement()
        selectedId = null
        errorText = null
        publish()
    }

    // --- Fin de tour -----------------------------------------------------------------------

    fun onEndTurn() {
        if (!canAct) return
        endTurn(LocalTurn(draft.toTurnPlan(), rushesPick))
    }

    /** Joue [mine] : coup de l'adversaire, résolution, puis présentation du tour. */
    private fun endTurn(mine: LocalTurn) {
        isResolving = true
        errorText = null
        selectedId = null
        publish()
        val before = engineState
        val motion = motionEnabled
        val turnConfig = config
        resolveJob = viewModelScope.launch {
            val result = when (val r = opponent.resolve(before, mine, turnConfig)) {
                is BattleTurnRunner.TurnOutcome.Done -> withContext(computeContext) { BattleTurnPresenter.prepare(r, turnConfig, motion) }
                is BattleTurnRunner.TurnOutcome.Failed -> r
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

    /** Applique un tour résolu : nouvel état du moteur, puis déroulé salle par salle (si animations actives) ou état final direct. */
    internal fun applyPrepared(p: PreparedTurn) {
        engineState = p.outcome.state
        // La pioche et l'énergie du nouveau tour n'apparaissent qu'après son annonce (sans animation : tout de suite)
        opening = if (motionEnabled && engineState.phase == TurnPhase.PLANNING) TurnOpening(p.outcome.beforeTurnStart, p.opening) else null
        draft = TurnDraft()
        rushesPick = null
        fullLog = fullLog + p.outcome.log
        opponent.onTurnOpened(engineState, config)
        if (p.frames.isNotEmpty()) {
            playback = Playback(p.frames)
            isResolving = true
            publish()
        } else {
            finishPresentation()
        }
    }

    /** Appelé par l'écran après la pause d'une image : passe à la suivante, ou termine le déroulé. */
    fun onCombatAdvance() {
        val current = playback ?: return
        playback = current.next()
        if (playback == null) finishPresentation() else publish()
    }

    private fun finishPresentation() {
        playback = null
        isResolving = false
        if (engineState.outcome != null) endGameVisible = true
        publish()
    }

    /** L'annonce du tour est passée : la pioche et l'énergie du tour apparaissent, puis les salles qui agissent à l'ouverture. */
    fun onTurnAnnounced() {
        val held = opening ?: return
        opening = null
        if (motionEnabled && held.frames.isNotEmpty()) {
            playback = Playback(held.frames)
            isResolving = true
        }
        publish()
    }

    /** Réglage système « réduire les animations » : sans animation, pas de déroulé ni d'annonce à attendre. */
    fun setMotionEnabled(enabled: Boolean) {
        motionEnabled = enabled
        if (enabled) return
        onTurnAnnounced()
        val shown = playback ?: return
        // Il ne reste que les mythiques à présenter : elles attendent le toucher, même sans animation
        val remaining = shown.frames.drop(shown.index)
        val intros = remaining.filter { it.intro != null }
        if (intros.isEmpty()) {
            finishPresentation()
        } else if (intros.size != remaining.size) {
            playback = Playback(intros)
            publish()
        }
    }

    // --- Panneaux --------------------------------------------------------------------------

    fun onDismissEndGame() {
        endGameVisible = false
        publish()
    }

    fun onShowEndGame() {
        if (_uiState.value.endGame == null || isResolving) return
        endGameVisible = true
        publish()
    }

    /** Toucher long sur une carte (main ou plateau) : ouvre sa fiche. */
    fun onShowDetail(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        // La fiche décrit ce qui est affiché : pendant l'annonce du tour, une salle a pu déjà changer la main du moteur
        detail = cardDetail(displayedState(), config, draft.plan(), id)
        publish()
    }

    fun onDismissDetail() {
        detail = null
        publish()
    }

    // --- Parties et decks ------------------------------------------------------------------

    /** Branche la source des decks de niveau ; la première reçue est gardée (elle a déjà lu le catalogue). */
    fun setOpponentSource(source: OpponentDeckSource) {
        if (opponentSource == null) opponentSource = source
    }

    /**
     * Tire un adversaire du niveau [chosen] et lance une partie contre lui. Faux s'il n'a pas pu être composé : la partie
     * en attente ne change pas.
     */
    suspend fun prepareMatch(chosen: DifficultyLevel, setting: OpponentDeckSetting = deckSetting): Boolean {
        if (!opponent.allowsRestart) return false
        drawJob?.cancel()
        deckSetting = setting
        val drawn = drawOpponent(chosen) ?: return false
        startAgainst(chosen, drawn, newSeed())
        return true
    }

    private suspend fun drawOpponent(chosen: DifficultyLevel): NamedDeck? = try {
        opponentSource?.draw(chosen, deck(playerDeckId).cards, deckSetting, Random(Random.nextLong()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Catalogue illisible : l'écran le signale, le jeu ne plante pas
        null
    }

    private fun startAgainst(chosen: DifficultyLevel, drawn: NamedDeck, newSeed: Long) {
        ai.setLevel(chosen)
        levelDeck = drawn
        opponentDeckId = drawn.id
        restart(newSeed)
    }

    private fun clearLevel() {
        opponent.cancel()
        drawJob?.cancel()
        ai.setLevel(null)
        levelDeck = null
    }

    /** L'adversaire face à [playerId] : celui du niveau affronté, sinon un deck fourni au hasard. */
    private fun opponentFor(playerId: String): String = levelDeck?.id ?: pickOpponentDeck(playerId)

    /**
     * Nouvelle partie : l'IA tire un nouveau deck (de son niveau, ou parmi les decks fournis, jamais celui du joueur), puis
     * la partie repart de zéro.
     */
    fun onNewGame(newSeed: Long = newSeed()) {
        // En ligne, la partie est celle du match : ni nouvelle partie, ni rejouer, ni autre deck
        if (!opponent.allowsRestart) return
        val current = ai.level
        if (current == null) {
            opponentDeckId = pickOpponentDeck(playerDeckId)
            restart(newSeed)
            return
        }
        // Un tirage est déjà en cours : un second toucher ne le recommence pas
        if (drawJob?.isActive == true) return
        drawJob = viewModelScope.launch(drawContext) {
            val drawn = drawOpponent(current) ?: levelDeck ?: return@launch
            startAgainst(current, drawn, newSeed)
        }
    }

    /** Outil de test : relance une partie avec les salles et les réglages de [setup]. */
    fun startRoomTest(setup: RoomTestSetup) {
        if (!opponent.allowsRestart) return
        clearLevel()
        roomTest = setup
        config = setup.applyTo(baseConfig)
        onNewGame()
    }

    /** Parcours des salles de test : [step] vaut +1 (suivante) ou -1 (précédente). */
    fun onRoomTestStep(step: Int) {
        roomTest?.let { startRoomTest(it.moved(step)) }
    }

    /** Quitter le combat : fin du mode test (ou abandon du match en ligne), et une partie propre attend le prochain lancement. */
    fun onLeaveBattle() {
        online?.let { session ->
            session.abandon(engineState.turn)
            session.detach()
            online = null
            opponent = ai
        }
        clearLevel()
        roomTest = null
        config = baseConfig
        onNewGame()
    }

    private fun restart(newSeed: Long) {
        resetGame(newSeed)
        val started = startGame()
        engineState = started.state
        fullLog = started.log
        opening = if (motionEnabled) TurnOpening(started.opening, openingOf(started)) else null
        opponent.onTurnOpened(engineState, config)
        publish()
    }

    /** Remet à zéro tout ce qui accompagne une partie, avant que la nouvelle (graine [newSeed]) ne soit créée. */
    private fun resetGame(newSeed: Long) {
        resolveJob?.cancel()
        resolveJob = null
        posterPaths = emptyList()
        gameId++
        seed = newSeed
        draft = TurnDraft()
        rushesPick = null
        selectedId = null
        errorText = null
        isResolving = false
        playback = null
        endGameVisible = false
        forfeited = false
        detail = null
    }

    /** « Rejouer » : même graine, donc mêmes salles, mêmes pioches et même IA. */
    fun onReplaySameSeed() {
        if (opponent.allowsRestart) restart(seed)
    }

    /** Changer de deck relance la partie, avec un nouvel adversaire tiré au hasard ; choisir le deck déjà actif ne fait rien. */
    fun onSelectPlayerDeck(id: String) {
        if (!opponent.allowsRestart || id == playerDeckId || decks.none { it.id == id }) return
        playerDeckId = id
        opponentDeckId = opponentFor(playerDeckId)
        restart(newSeed())
    }

    /**
     * Reçoit les decks complets du joueur. [activeId] : celui qu'il a choisi ; quand ce choix change, il devient le deck
     * joué. La partie repart si le deck joué change (choix ou cartes), ou disparaît.
     */
    fun setPlayerDecks(playerDecks: List<NamedDeck>, activeId: String?) {
        val before = deck(playerDeckId)
        decks = playerDecks + builtIn
        deckOptions = decks.map(::deckOptionOf)
        val chosen = activeId?.takeIf { it != activePlayerDeck && playerDecks.any { d -> d.id == it } }
        activePlayerDeck = activeId
        playerDeckId = chosen ?: playerDeckId.takeIf { id -> decks.any { it.id == id } } ?: decks.first().id
        // En ligne, le deck du match ne change pas : le choix vaudra pour la prochaine partie solo
        if (deck(playerDeckId) == before || !opponent.allowsRestart) {
            publish()
            return
        }
        if (opponentDeckId == playerDeckId) opponentDeckId = pickOpponentDeck(playerDeckId)
        restart(newSeed())
    }

    /** Pseudo du compte affiché comme nom du joueur ; null : le nom du deck. */
    fun setPlayerName(name: String?) {
        if (name == accountName) return
        accountName = name
        publish()
    }

    /** Outil de test : impose le deck de l'IA (jamais le même que celui du joueur). */
    fun onSelectOpponentDeck(id: String) {
        if (!opponent.allowsRestart || id == opponentDeckId || id == playerDeckId || decks.none { it.id == id }) return
        clearLevel()
        opponentDeckId = id
        restart(newSeed())
    }

    // --- Partie en ligne -------------------------------------------------------------------

    /** Lance le match en ligne [setup] (graine fixée par le salon) contre le joueur distant de [session]. */
    fun startOnline(setup: OnlineBattleSetup, session: OnlineBattleSession) {
        attachOnline(setup, session)
        restart(setup.seed)
    }

    /**
     * Reprend un match en ligne après la mort du processus : la partie est rejouée depuis la graine jusqu'au tour en cours
     * (le journal des tours passés est perdu). Un coup déjà envoyé pour ce tour est attendu de nouveau ; une fin
     * calculée au rejeu est écrite dans le match.
     */
    fun resumeOnline(resume: OnlineResume, session: OnlineBattleSession) {
        // Mes coups des tours complets, et celui du tour ouvert s'il est parti : plus de Clap! jusque-là
        attachOnline(resume.setup, session, sentTurn = resume.turns.size + if (resume.pending != null) 1 else 0)
        val restored = resume.restore(config)
        resetGame(resume.setup.seed)
        engineState = restored.state.seenBy(resume.setup.seat)
        fullLog = emptyList()
        opening = null
        resumedTurn = engineState.turn
        // Le tour ouvert a commencé côté serveur : le chrono repart de son début réel. Une horloge d'appareil en retard sur
        // le serveur ne donne pas de temps de plus (début ramené à maintenant au plus tard, soit au plus 60 s)
        resume.turnOpenedAtMillis?.let { opened ->
            clockTurn = engineState.turn
            clockStartMillis = minOf(opened, nowMillis())
        }
        opponent.onTurnOpened(engineState, config)
        restored.conclude?.let { (turn, end) -> session.conclude(turn, end) }
        // Les coups par défaut déjà lus comptent pour la défaite de l'adversaire absent
        resume.opponentDefaults.forEachIndexed { index, forfeit -> session.noteOpponentTurn(index + 1, forfeit) }
        if (engineState.outcome != null) endGameVisible = true
        publish()
        val pending = restored.pending ?: return
        // Mon coup est déjà parti : l'écran le rejoue tel quel, Rushes compris, puis attend celui de l'adversaire
        pending.rushesPick?.let { pick -> engineState = BattleEngine.chooseRushes(engineState, Side.A, pick) }
        endTurn(LocalTurn(pending.plan, pending.rushesPick))
    }

    private fun attachOnline(setup: OnlineBattleSetup, session: OnlineBattleSession, sentTurn: Int = 0) {
        online?.detach()
        resumedTurn = null
        clockTurn = 0
        idle = IdleClock(nowMillis())
        clearLevel()
        roomTest = null
        config = baseConfig
        online = session
        opponent = RemoteOpponent(session, computeContext, onWaiting = ::publish, absentWaitMillis = ::absentWaitMillis)
        session.attach(setup, viewModelScope, ::publish, sentTurn)
    }

    /** Abandon confirmé d'un match en ligne : la défaite s'affiche tout de suite, le joueur quitte depuis le panneau de fin. */
    fun onAbandonOnline() {
        online?.abandon(engineState.turn)
    }

    /**
     * Le chrono du tour en ligne vient de démarrer (annonces passées) : l'instant est gardé ici pour qu'un écran recréé en
     * cours de tour s'y recale. Sans effet s'il a déjà démarré pour ce tour (ou en reprise, où il est déjà posé).
     */
    fun onTurnClockStarted() {
        if (online == null || clockTurn == engineState.turn) return
        clockTurn = engineState.turn
        clockStartMillis = nowMillis()
        publish()
    }

    /**
     * Temps à attendre avant d'écrire un coup par défaut à la place d'un adversaire absent au tour [turn] : la fin de son
     * temps plus la marge, à partir du début du chrono. Sans début connu, le délai entier à partir de maintenant.
     */
    private fun absentWaitMillis(turn: Int): Long {
        val delayMillis = OnlineProtocol.ABSENT_DELAY_S * 1_000L
        if (clockTurn != turn) return delayMillis
        return (clockStartMillis + delayMillis - nowMillis()).coerceIn(0L, delayMillis)
    }

    /** Le chrono du tour [turn] est ouvert à l'écran : l'alerte d'inactivité peut se lever (une fois par tour, gardée ici). */
    fun onIdleClockOpened(turn: Int) {
        if (online != null && idle.clockOpened(turn, nowMillis())) publish()
    }

    /** Le joueur n'a plus touché l'écran et le compte à rebours est passé : défaite pour lui. */
    fun onIdleForfeit() {
        online?.forfeitIdle()
    }

    /** Clap! sur un match misé (au tour ouvert) ; sans mise, le clap reste un effet de l'écran seulement. */
    fun onClap() {
        online?.clap(engineState.turn)
    }

    /** Réessayer l'échange réseau qui a échoué (coup, fin, écoute du match). */
    fun onRetryOnline() {
        online?.retry()
    }

    private fun publish() {
        if (online != null) idle.waiting(nowMillis(), opponent.isWaiting)
        val onlineUi = online?.ui(waiting = opponent.isWaiting, scoreReached = engineState.outcome != null, turn = engineState.turn)
            ?.copy(
                resumedTurn = resumedTurn, turnClockStartMillis = clockStartMillis.takeIf { clockTurn == engineState.turn },
                idleAlertAtMillis = idle.alertAtMillis,
            )
        // Match en ligne gagné ou perdu sans aller aux points : tout déroulé s'arrête et le panneau de fin s'ouvre
        val forfeit = onlineUi?.ending?.takeIf { it.result != OnlineResult.NO_WINNER }
        if (forfeit != null && !forfeited) {
            forfeited = true
            resolveJob?.cancel()
            playback = null
            opening = null
            isResolving = false
            draft = TurnDraft()
            selectedId = null
            detail = null
            endGameVisible = true
        }
        placementCache.clear()
        if (canAct) opponent.onTurnPlayable()
        val base = toUiState(displayedState(), draft.plan(), config, fullLog, selectedId)
        val shown = playback
        val frame = shown?.current
        // Partie finie : plus aucun choix à faire
        val over = engineState.outcome != null || onlineUi?.over == true
        // Pendant l'annonce du tour, une Fuite de Scénario révélée à cette ouverture ne montre pas encore la main
        val leakPending = opening?.start?.handsExposed == false
        _uiState.value = base.copy(
            // Le choix des Rushes attend que le tour soit entièrement ouvert
            rushes = if (opening != null || shown != null || over) emptyList() else base.rushes,
            opponentHand = if (leakPending) null else base.opponentHand,
            rooms = frame?.rooms ?: base.rooms,
            hand = frame?.hand ?: base.hand,
            drawnIds = frame?.drawn ?: emptySet(),
            returningIds = frame?.returning ?: emptySet(),
            errorText = errorText,
            isResolving = isResolving,
            // En ligne, le bandeau d'attente nomme l'adversaire (voir online)
            opponentThinking = opponent.isWaiting && online == null,
            online = onlineUi,
            endGame = forfeit?.let { forfeitEndGame(it, online?.setup?.opponentName.orEmpty(), idle = online?.idleForfeit == true) } ?: base.endGame,
            combat = if (shown == null || frame == null) null else CombatUi(
                shown.index, shown.frames.size, frame.holdMillis, frame.focusRoom, frame.attack, frame.damage, frame.intro,
                frame.ignite, frame.scene, frame.roomEffect, frame.piracy, frame.flights, frame.crown,
            ),
            energyLeft = frame?.energy ?: base.energyLeft,
            energyTotal = frame?.energy ?: base.energyTotal,
            choicePrompt = draft.choiceFor?.takeUnless { over }?.let { id -> engineState.playerA.hand.firstOrNull { it.instanceId == id }?.def?.let(::displayName) },
            endGameVisible = endGameVisible && shown == null,
            detail = detail,
            seed = seed,
            gameId = gameId,
            roomTest = roomTest,
            decks = deckOptions,
            playerDeckId = playerDeckId,
            opponentDeckId = opponentDeckId,
            playerName = online?.setup?.myName ?: accountName ?: deck(playerDeckId).name,
            opponentName = online?.setup?.opponentName ?: deck(opponentDeckId).name,
            posterPaths = posterPaths,
        )
    }

    /** État affiché : le moteur, sauf que la pioche et l'énergie restent celles d'avant tant que l'annonce du tour n'est pas passée. */
    private fun displayedState(): BattleState {
        val held = opening?.start ?: return engineState
        // Les jetons et déplacements d'une salle à l'ouverture n'apparaissent eux aussi qu'après l'annonce
        val rooms = engineState.rooms.map { it.copy(seatsA = held.rooms[it.index].seatsA, seatsB = held.rooms[it.index].seatsB) }
        return engineState.copy(playerA = held.playerA, playerB = held.playerB, rooms = rooms)
    }

    private fun newSeed(): Long = Random.nextLong(1, 1_000_000)
}
