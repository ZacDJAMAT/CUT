package com.saturne.cut.ui.screens.battle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.OpponentDeckSource
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.MythicTestDecks
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import com.saturne.cut.ui.screens.battle.devtools.RoomTestSetup
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnPresenter
import com.saturne.cut.ui.screens.battle.sequence.BattleTurnRunner
import com.saturne.cut.ui.screens.battle.sequence.CombatSequenceBuilder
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
class BattleTestViewModel(
    private val baseConfig: BattleConfig = RealBattleConfig.WITH_ROOMS,
    decks: List<NamedDeck> = RealDecks.all + MythicTestDecks.all,
    /** Contexte du tirage lancé par « Nouvelle partie » ; remplacé par les tests, qui n'ont pas de thread principal. */
    private val drawContext: CoroutineContext = EmptyCoroutineContext,
) : ViewModel() {
    private var ai: BattleAi = GreedyAi()
    private var opponentSource: OpponentDeckSource? = null
    /** Niveau affronté ; null hors d'un niveau. */
    private var level: DifficultyLevel? = null
    /** Deck tiré pour le niveau affronté. */
    private var levelDeck: NamedDeck? = null
    private var drawJob: Job? = null

    /** Réglages de la partie en cours : ceux de base, ou ceux d'une salle de test. */
    private var config: BattleConfig = baseConfig
    private var roomTest: RoomTestSetup? = null
    /** Numéro de la partie : change à chaque relance, même à graine identique. */
    private var gameId = 0

    /** Decks fournis avec l'app. */
    private val builtIn: List<NamedDeck> = decks
    /** L'IA tire son deck parmi les 5 decks d'équilibrage ; à défaut, parmi les decks fournis. */
    private val aiDecks: List<NamedDeck> = decks.filter { deck -> RealDecks.all.any { it.id == deck.id } }.ifEmpty { decks }
    /** Tous les decks connus : ceux du joueur (voir [setPlayerDecks]), puis les decks fournis. */
    private var decks: List<NamedDeck> = decks
    /** Dernier deck choisi par le joueur dans l'écran des decks. */
    private var activePlayerDeck: String? = null

    private val _uiState = MutableStateFlow(BattleTestUiState())
    val uiState: StateFlow<BattleTestUiState> = _uiState.asStateFlow()

    private var seed: Long = Random.nextLong(1, 1_000_000)
    private var aiRandom: Random = Random(seed * 31 + 2)
    private var pending: List<PlaceCard> = emptyList()
    /** Cinéma Ambulant : déplacements préparés avec les poses. */
    private var moves: List<MoveCard> = emptyList()
    /** Choix des cartes posées qui en demandent un (Choisis ton histoire), par instanceId. */
    private var choices: Map<Int, StatChoice> = emptyMap()
    /** Carte posée dont le choix est en attente : le dialogue est ouvert tant qu'elle n'est pas nulle. */
    private var choiceFor: Int? = null
    private var selectedId: Int? = null
    private var errorText: String? = null
    private var isResolving = false
    private var motionEnabled = true
    private var playerDeckId = decks.first().id
    /** L'IA tire au hasard un des decks autres que celui du joueur à chaque nouvelle partie (voir [onNewGame]). */
    private var opponentDeckId = pickOpponentDeck(playerDeckId)
    private var deckOptions: List<DeckOption> = decks.map(::toDeckOption)
    /** Résolution en cours : annulée si on relance une partie, pour ne jamais appliquer un tour périmé. */
    private var resolveJob: Job? = null
    private var engineState: BattleState
    /**
     * Donne d'avant la pioche et l'énergie du tour en cours : la main et l'énergie affichées restent celles-ci jusqu'à la
     * fin de l'annonce du tour. Null quand rien n'est retenu (animations réduites, partie finie, annonce passée).
     */
    private var heldStart: BattleState? = null
    /** Effets de salle de l'ouverture du tour, en attente de la fin de son annonce. */
    private var openingFrames: List<CombatFrame> = emptyList()
    private var fullLog: List<String>
    private var frames: List<CombatFrame>? = null
    private var frameIndex = 0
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
        heldStart = started.opening
        openingFrames = openingOf(started)
        publish()
    }

    private fun openingOf(started: BattleTurnRunner.Started): List<CombatFrame> =
        CombatSequenceBuilder.buildOpening(started.opening, started.state, started.events, config)

    private fun deck(id: String): NamedDeck = levelDeck?.takeIf { it.id == id } ?: decks.first { it.id == id }

    /** Un deck de l'IA au hasard, sauf [playerId] (le seul deck disponible s'il n'y en a pas d'autre). */
    private fun pickOpponentDeck(playerId: String): String = (aiDecks.filter { it.id != playerId }.ifEmpty { aiDecks }).random().id

    private fun startGame(): BattleTurnRunner.Started =
        BattleTurnRunner.start(deck(playerDeckId).cards, deck(opponentDeckId).cards, config, seed, ai, aiRandom)

    private val canAct: Boolean get() = !isResolving && heldStart == null && engineState.phase == TurnPhase.PLANNING && choiceFor == null && engineState.playerA.rushes.isEmpty()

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
            move(id, roomIndex)
            return
        }
        val candidate = pending + PlaceCard(id, roomIndex, replaces)
        if (MoveValidator.validate(engineState, Side.A, plan(candidate), config) != null) return
        pending = candidate
        selectedId = null
        // Une carte à choix (Bandersnatch) ouvre son panneau de choix tout de suite
        val placed = engineState.playerA.hand.firstOrNull { it.instanceId == id }?.def as? FilmDef
        if (placed?.ability == MythicAbility.CHOISIS_TON_HISTOIRE) choiceFor = id
        publish()
    }

    private fun plan(placements: List<PlaceCard> = pending, movement: List<MoveCard> = moves) = TurnPlan(placements, moves = movement)

    /** Une carte de votre camp déjà en salle : la « poser » ailleurs, c'est la déplacer. */
    private fun isOnBoard(id: Int) = engineState.rooms.any { room -> room.seatsA.any { it.card.instanceId == id } }

    private fun move(id: Int, roomIndex: Int) {
        val candidate = moves + MoveCard(id, roomIndex)
        if (MoveValidator.validate(engineState, Side.A, plan(movement = candidate), config) != null) return
        moves = candidate
        selectedId = null
        publish()
    }

    /** Un déplacement annulé peut reprendre un siège : les dernières poses qui n'y tiennent plus sont retirées. */
    private fun dropUnfitting() {
        while (pending.isNotEmpty() && MoveValidator.validate(engineState, Side.A, plan(), config) != null) {
            dropChoicesOf(pending.last().instanceId)
            pending = pending.dropLast(1)
        }
    }

    /** Rushes : garde la carte [cardId] ; refusé tant que le tour n'est pas ouvert à l'écran. */
    fun onChooseRushes(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        if (isResolving || heldStart != null) return
        val sink = ListSink()
        val next = BattleEngine.chooseRushes(engineState, Side.A, id, sink)
        if (next === engineState) return
        engineState = next
        fullLog = fullLog + BattleLogFormatter.format(sink.events, BattleTurnRunner.namesOf(next))
        publish()
    }

    /** Réponse au dialogue « Choisis ton histoire » ; sans réponse (temps écoulé), les PV sont choisis. */
    fun onChooseStat(choice: StatChoice) {
        val id = choiceFor ?: return
        choices = choices + (id to choice)
        choiceFor = null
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
        if (target != null) {
            val plan = plan(pending + PlaceCard(id, roomIndex, target.toIntOrNull()))
            return MoveValidator.validate(engineState, Side.A, plan, config) == null
        }
        val key = id * 16 + roomIndex
        val slot = key and (CACHE_SIZE - 1)
        if (cacheKeys[slot] == key) return cacheValues[slot]
        val candidate = if (isOnBoard(id)) plan(movement = moves + MoveCard(id, roomIndex)) else plan(pending + PlaceCard(id, roomIndex))
        val ok = MoveValidator.validate(engineState, Side.A, candidate, config) == null
        cacheKeys[slot] = key
        cacheValues[slot] = ok
        return ok
    }

    /** L'erreur affichée disparaît seule (l'écran appelle ceci après quelques secondes). */
    fun onClearError() { if (errorText != null) { errorText = null; publish() } }

    fun onUndo() {
        if (!canAct || (pending.isEmpty() && moves.isEmpty())) return
        if (pending.isEmpty()) moves = moves.dropLast(1) else {
            dropChoicesOf(pending.last().instanceId)
            pending = pending.dropLast(1)
        }
        selectedId = null
        errorText = null
        publish()
    }

    /** La pose de [id] est annulée : son choix l'est aussi. */
    private fun dropChoicesOf(id: Int) {
        choices = choices - id
        if (choiceFor == id) choiceFor = null
    }

    fun onUndoCard(cardId: String) {
        val id = cardId.toIntOrNull()
        if (canAct && moves.any { it.instanceId == id }) {
            moves = moves.filterNot { it.instanceId == id }
            dropUnfitting()
            selectedId = null
            publish()
            return
        }
        if (!canAct || pending.isEmpty()) return
        dropChoicesOf(id ?: pending.last().instanceId)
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
        val planA = TurnPlan(pending, choices.filterKeys { id -> pending.any { it.instanceId == id } }, moves)
        val rnd = aiRandom
        val opponent = ai
        val motion = motionEnabled
        resolveJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                val aiCap = if (roomTest?.unlimitedEnergy == true) baseConfig.energyAt(before.turn) else Int.MAX_VALUE
                when (val r = BattleTurnRunner.resolve(before, planA, opponent, rnd, config, aiCap)) {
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

    /** Applique un tour résolu : nouvel état du moteur, puis déroulé salle par salle (si animations actives) ou état final direct. */
    internal fun applyPrepared(p: PreparedTurn) {
        engineState = p.outcome.state
        // La pioche et l'énergie du nouveau tour n'apparaissent qu'après son annonce (sans animation : tout de suite)
        heldStart = if (motionEnabled && engineState.phase == TurnPhase.PLANNING) p.outcome.beforeTurnStart else null
        openingFrames = if (heldStart != null) p.opening else emptyList()
        pending = emptyList()
        moves = emptyList()
        choices = emptyMap()
        choiceFor = null
        fullLog = fullLog + p.outcome.log
        if (p.frames.isNotEmpty()) {
            frames = p.frames
            frameIndex = 0
            isResolving = true
            publish()
        } else {
            finishPresentation()
        }
    }

    /** Appelé par l'écran après la pause d'une image : passe à la suivante, ou termine le déroulé. */
    fun onCombatAdvance() {
        val current = frames ?: return
        frameIndex++
        if (frameIndex >= current.size) finishPresentation() else publish()
    }

    private fun finishPresentation() {
        frames = null
        frameIndex = 0
        isResolving = false
        if (engineState.outcome != null) endGameVisible = true
        publish()
    }

    /** L'annonce du tour est passée : la pioche et l'énergie du tour apparaissent, puis les salles qui agissent à l'ouverture. */
    fun onTurnAnnounced() {
        if (heldStart == null) return
        heldStart = null
        if (motionEnabled && openingFrames.isNotEmpty()) {
            frames = openingFrames
            frameIndex = 0
            isResolving = true
        }
        openingFrames = emptyList()
        publish()
    }

    /** Réglage système « réduire les animations » : sans animation, pas de déroulé ni d'annonce à attendre. */
    fun setMotionEnabled(enabled: Boolean) {
        motionEnabled = enabled
        if (!enabled) onTurnAnnounced()
        val shown = frames
        if (!enabled && shown != null) {
            // Il ne reste que les mythiques à présenter : elles attendent le toucher, même sans animation
            val remaining = shown.drop(frameIndex)
            val intros = remaining.filter { it.intro != null }
            if (intros.isEmpty()) finishPresentation() else if (intros.size != remaining.size) {
                frames = intros
                frameIndex = 0
                publish()
            }
        }
    }

    // --- Panneaux --------------------------------------------------------------------------

    fun onDismissEndGame() { endGameVisible = false; publish() }
    fun onShowEndGame() { if (engineState.outcome != null && !isResolving) { endGameVisible = true; publish() } }

    /** Toucher long sur une carte (main ou plateau) : ouvre sa fiche. */
    fun onShowDetail(cardId: String) {
        val id = cardId.toIntOrNull() ?: return
        // La fiche décrit ce qui est affiché : pendant l'annonce du tour, une salle a pu déjà changer la main du moteur
        detail = cardDetail(displayedState(), config, plan(), id)
        publish()
    }

    fun onDismissDetail() { detail = null; publish() }

    // --- Parties et decks ------------------------------------------------------------------

    /** Branche la source des decks de niveau ; la première reçue est gardée (elle a déjà lu le catalogue). */
    fun setOpponentSource(source: OpponentDeckSource) {
        if (opponentSource == null) opponentSource = source
    }

    /**
     * Tire un adversaire du niveau [chosen] et lance une partie contre lui. Faux s'il n'a pas pu être composé : la partie
     * en attente ne change pas.
     */
    suspend fun prepareMatch(chosen: DifficultyLevel): Boolean {
        drawJob?.cancel()
        val drawn = drawOpponent(chosen) ?: return false
        startAgainst(chosen, drawn, Random.nextLong(1, 1_000_000))
        return true
    }

    private suspend fun drawOpponent(chosen: DifficultyLevel): NamedDeck? = try {
        opponentSource?.draw(chosen, Random(Random.nextLong()))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Catalogue illisible : l'écran le signale, le jeu ne plante pas
        null
    }

    private fun startAgainst(chosen: DifficultyLevel, drawn: NamedDeck, newSeed: Long) {
        level = chosen
        levelDeck = drawn
        ai = chosen.ai()
        opponentDeckId = drawn.id
        restart(newSeed)
    }

    private fun clearLevel() {
        drawJob?.cancel()
        level = null
        levelDeck = null
        ai = GreedyAi()
    }

    /** L'adversaire face à [playerId] : celui du niveau affronté, sinon un deck fourni au hasard. */
    private fun opponentFor(playerId: String): String = levelDeck?.id ?: pickOpponentDeck(playerId)

    /**
     * Nouvelle partie : l'IA tire un nouveau deck (de son niveau, ou parmi les decks fournis, jamais celui du joueur), puis
     * la partie repart de zéro.
     */
    fun onNewGame(newSeed: Long = Random.nextLong(1, 1_000_000)) {
        val current = level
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
        clearLevel()
        roomTest = setup
        config = setup.applyTo(baseConfig)
        onNewGame()
    }

    /** Parcours des salles de test : [step] vaut +1 (suivante) ou -1 (précédente). */
    fun onRoomTestStep(step: Int) {
        roomTest?.let { startRoomTest(it.moved(step)) }
    }

    /** Quitter le combat : fin du mode test, et une partie propre attend le prochain lancement. */
    fun onLeaveBattle() {
        clearLevel()
        roomTest = null
        config = baseConfig
        onNewGame()
    }

    private fun restart(newSeed: Long) {
        resolveJob?.cancel()
        resolveJob = null
        posterPaths = emptyList()
        gameId++
        seed = newSeed
        aiRandom = Random(newSeed * 31 + 2)
        val started = startGame()
        engineState = started.state
        fullLog = started.log
        heldStart = if (motionEnabled) started.opening else null
        openingFrames = if (motionEnabled) openingOf(started) else emptyList()
        pending = emptyList()
        moves = emptyList()
        choices = emptyMap()
        choiceFor = null
        selectedId = null
        errorText = null
        isResolving = false
        frames = null
        frameIndex = 0
        endGameVisible = false
        detail = null
        publish()
    }

    /** « Rejouer » : même graine, donc mêmes salles, mêmes pioches et même IA. */
    fun onReplaySameSeed() = restart(seed)

    /** Changer de deck relance la partie, avec un nouvel adversaire tiré au hasard ; choisir le deck déjà actif ne fait rien. */
    fun onSelectPlayerDeck(id: String) {
        if (id == playerDeckId || decks.none { it.id == id }) return
        playerDeckId = id
        opponentDeckId = opponentFor(playerDeckId)
        restart(Random.nextLong(1, 1_000_000))
    }

    /**
     * Reçoit les decks complets du joueur. [activeId] : celui qu'il a choisi ; quand ce choix change, il devient le deck
     * joué. La partie repart si le deck joué change (choix ou cartes), ou disparaît.
     */
    fun setPlayerDecks(playerDecks: List<NamedDeck>, activeId: String?) {
        val before = deck(playerDeckId)
        decks = playerDecks + builtIn
        deckOptions = decks.map(::toDeckOption)
        val chosen = activeId?.takeIf { it != activePlayerDeck && playerDecks.any { d -> d.id == it } }
        activePlayerDeck = activeId
        playerDeckId = chosen ?: playerDeckId.takeIf { id -> decks.any { it.id == id } } ?: decks.first().id
        if (deck(playerDeckId) == before) {
            publish()
            return
        }
        if (opponentDeckId == playerDeckId) opponentDeckId = pickOpponentDeck(playerDeckId)
        restart(Random.nextLong(1, 1_000_000))
    }

    /** Outil de test : impose le deck de l'IA (jamais le même que celui du joueur). */
    fun onSelectOpponentDeck(id: String) {
        if (id == opponentDeckId || id == playerDeckId || decks.none { it.id == id }) return
        clearLevel()
        opponentDeckId = id
        restart(Random.nextLong(1, 1_000_000))
    }

    private fun publish() {
        cacheKeys.fill(-1)
        val base = toUiState(displayedState(), plan(), config, fullLog, selectedId)
        val shown = frames
        val frame = shown?.getOrNull(frameIndex)
        // Pendant l'annonce du tour, une Fuite de Scénario révélée à cette ouverture ne montre pas encore la main
        val leakPending = heldStart?.handsExposed == false
        _uiState.value = base.copy(
            // Le choix des Rushes attend que le tour soit entièrement ouvert
            rushes = if (heldStart != null || shown != null) emptyList() else base.rushes,
            opponentHand = if (leakPending) null else base.opponentHand,
            rooms = frame?.rooms ?: base.rooms,
            hand = frame?.hand ?: base.hand,
            drawnIds = frame?.drawn ?: emptySet(),
            returningIds = frame?.returning ?: emptySet(),
            errorText = errorText,
            isResolving = isResolving,
            combat = frame?.let { CombatUi(frameIndex, shown.size, it.holdMillis, it.focusRoom, it.attack, it.damage, it.intro, it.ignite, it.scene, it.roomEffect, it.piracy, it.flights) },
            energyLeft = frame?.energy ?: base.energyLeft,
            energyTotal = frame?.energy ?: base.energyTotal,
            choicePrompt = choiceFor?.let { id -> engineState.playerA.hand.firstOrNull { it.instanceId == id }?.def?.let(::displayName) },
            endGameVisible = endGameVisible && shown == null,
            detail = detail,
            seed = seed,
            gameId = gameId,
            roomTest = roomTest,
            decks = deckOptions,
            playerDeckId = playerDeckId,
            opponentDeckId = opponentDeckId,
            playerName = deck(playerDeckId).name,
            opponentName = deck(opponentDeckId).name,
            posterPaths = posterPaths,
        )
    }

    /** État affiché : le moteur, sauf que la pioche et l'énergie restent celles d'avant tant que l'annonce du tour n'est pas passée. */
    private fun displayedState(): BattleState {
        val held = heldStart ?: return engineState
        // Les jetons et déplacements d'une salle à l'ouverture n'apparaissent eux aussi qu'après l'annonce
        val rooms = engineState.rooms.map { it.copy(seatsA = held.rooms[it.index].seatsA, seatsB = held.rooms[it.index].seatsB) }
        return engineState.copy(playerA = held.playerA, playerB = held.playerB, rooms = rooms)
    }

    /** Fiche d'un deck pour le sélecteur : totaux des films et une ligne par carte (films puis personnes, par coût). */
    private fun toDeckOption(deck: NamedDeck): DeckOption {
        val films = deck.cards.filterIsInstance<FilmDef>().sortedBy { it.cost }
        val persons = deck.cards.filterIsInstance<PersonDef>().sortedBy { it.cost }
        val lines = films.map { "${it.cost} · ${it.name} · ${it.atk} ATK / ${it.pv} PV" } +
            persons.map { "${it.cost} · ${it.name} · " + if (it.kind == CardKind.ACTOR) "+${it.bonus} ATK" else "+${it.bonus} PV" }
        return DeckOption(
            id = deck.id, name = deck.name, description = deck.description,
            summary = "Films : ${films.sumOf { it.atk }} ATK / ${films.sumOf { it.pv }} PV · coût total ${deck.cards.sumOf { it.cost }}",
            cards = lines,
        )
    }

    private companion object { const val CACHE_SIZE = 64 }
}
