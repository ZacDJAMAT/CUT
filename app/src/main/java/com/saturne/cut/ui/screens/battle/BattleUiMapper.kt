package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.ui.screens.battle.online.OnlineEnding
import com.saturne.cut.ui.screens.battle.online.OnlineResult
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.ui.components.battle.TurnAct
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi

/*
 * Traduit l'état du moteur en modèles d'affichage du camp A (le joueur humain).
 * Fonctions pures : AUCUNE règle de jeu ici. Les ATK/PV effectifs et les multiplicateurs viennent de
 * [AuraCalculator], les captures et la victoire de [GameOutcome], les textes de salle de [RoomInfo].
 * Les poses en attente ne sont PAS comptées dans les totaux ; un aperçu séparé montre les totaux « après pose ».
 */

/** Titre réel (CardVisuals) ou, à défaut (cartes de test), nom de la définition. */
internal fun displayName(def: CardDef): String = CardVisuals.find(def.id)?.title ?: def.name

fun actOf(turn: Int, config: BattleConfig): TurnAct = when {
    config.isLastTurn(turn) -> TurnAct.LAST_DAY
    turn < config.combatStartTurn -> TurnAct.PREPARATION
    else -> TurnAct.COMBAT
}

/** Premier tour d'un acte : le tour 1 ouvre l'acte I, puis chaque changement d'acte. */
fun startsAct(turn: Int, config: BattleConfig): Boolean =
    turn == 1 || (turn > 1 && actOf(turn - 1, config) != actOf(turn, config))

fun toUiState(
    state: BattleState,
    pendingPlan: TurnPlan,
    config: BattleConfig,
    log: List<String>,
    selectedInstanceId: Int? = null,
): BattleUiState {
    val me = state.playerA
    val pendingInstances = pendingPlan.placements.mapNotNull { p ->
        me.hand.firstOrNull { it.instanceId == p.instanceId }?.let { it to p.roomIndex }
    }
    val spent = pendingInstances.sumOf { (card, room) -> RoomRules.playCost(state.rooms[room].activeEffect, card.def, state.turn, config) }
    val energyLeft = (me.energy - spent).coerceAtLeast(0)
    val pendingIds = pendingInstances.mapTo(HashSet()) { it.first.instanceId }
    val hand = me.hand.filter { it.instanceId !in pendingIds }.map { card ->
        // Coût le plus bas parmi les salles : la carte reste jouable si une salle la rend abordable
        val cheapest = state.rooms.minOf { RoomRules.playCost(it.activeEffect, card.def, state.turn, config) }
        val face = handFace(card)
        if (cheapest == card.def.cost) face else face.copy(playCost = cheapest)
    }
    val finished = state.outcome != null
    val movable = movableCards(state, config, pendingPlan)
    val rooms = roomsUi(state, config, pendingInstances, replaces = replacesOf(pendingPlan), moves = pendingPlan.moves).map { room ->
        room.copy(movable = room.mySlots.mapNotNullTo(HashSet()) { face -> face?.id?.takeIf { it in movable } })
    }
    // La carte choisie au toucher vient de la main, ou du plateau si elle peut être déplacée
    val chosenId = selectedInstanceId?.toString()
    val selected = hand.firstOrNull { it.id == chosenId }
        ?: rooms.firstNotNullOfOrNull { room -> room.mySlots.firstOrNull { it?.id == chosenId && it?.id in room.movable } }

    return BattleUiState(
        turn = state.turn,
        maxTurns = config.turns,
        act = actOf(state.turn, config),
        actStart = startsAct(state.turn, config),
        lastDay = config.isLastTurn(state.turn),
        energyLeft = energyLeft,
        energyTotal = me.energy,
        rooms = rooms,
        hand = hand,
        selectedCardId = selected?.id,
        selectedTitle = selected?.title,
        hasProgress = !finished && (state.turn > 1 || pendingInstances.isNotEmpty() || pendingPlan.moves.isNotEmpty()),
        pendingCount = pendingInstances.size,
        log = log,
        endGame = state.outcome?.let { buildEndGame(it, rooms) },
        // La main entière visible rend inutile le rappel de la carte vue par Premiers mots
        seenOpponentCard = if (state.handsExposed) null
        else me.seenOpponentCard?.let { id -> state.playerB.hand.firstOrNull { it.instanceId == id } }?.let(::handFace),
        opponentHand = if (state.handsExposed) state.playerB.hand.map(::handFace) else null,
        rushes = me.rushes.map(::handFace),
    )
}

/** Cinéma Ambulant : vos cartes qui peuvent encore partir ce tour-ci (celles déjà déplacées se touchent pour annuler). */
private fun movableCards(state: BattleState, config: BattleConfig, plan: TurnPlan): Set<String> {
    if (state.phase != TurnPhase.PLANNING) return emptySet()
    return state.rooms.flatMapIndexedTo(HashSet()) { from, room ->
        room.seats(Side.A)
            .filter { s -> MoveValidator.canLeave(state, from, s, config) && plan.moves.none { it.instanceId == s.card.instanceId } }
            .map { it.card.instanceId.toString() }
    }
}

// --- Fin de partie ---------------------------------------------------------------------------

fun buildEndGame(outcome: GameOutcome, rooms: List<RoomUi>): EndGameUi {
    val c = outcome.captures
    val mine = c.count(Side.A)
    val theirs = c.count(Side.B)
    val result = when (outcome) {
        is GameOutcome.Win -> if (outcome.winner == Side.A) GameResult.VICTORY else GameResult.DEFEAT
        is GameOutcome.Draw -> GameResult.DRAW
    }
    return EndGameUi(
        result = result,
        roomsMine = mine,
        roomsTheirs = theirs,
        rooms = rooms.mapIndexed { i, r ->
            val star = starOf(r)
            EndRoomUi(
                i, r.name, r.art,
                when (c.byRoom.getOrNull(i)) { Side.A -> RoomResult.MINE; Side.B -> RoomResult.THEIRS; null -> RoomResult.TIED },
                r.myPv, r.theirPv, r.myAtk, r.theirAtk,
                star = star?.first, starIsMine = star?.second ?: true, scoredByAtk = r.scoredByAtk,
            )
        },
        totalPvMine = c.totalPvA,
        totalPvTheirs = c.totalPvB,
        decidedByPv = outcome is GameOutcome.Win && mine == theirs,
    )
}

/** Fin d'un match en ligne sans décompte des salles : victoire ou défaite par forfait, avec sa raison. */
internal fun forfeitEndGame(ending: OnlineEnding, opponentName: String, idle: Boolean = false): EndGameUi {
    val won = ending.result == OnlineResult.WON
    val text = when (ending.reason) {
        EndReason.CLAIM -> if (won) "$opponentName n'a pas joué à temps." else "Vous n'avez pas joué à temps : $opponentName gagne."
        EndReason.INVALID_MOVE -> if (won) "$opponentName a envoyé un coup invalide." else "Votre coup a été refusé par le moteur du jeu."
        else -> if (won) "$opponentName a quitté la partie." else if (idle) "Abandon pour inactivité." else "Vous avez quitté la partie."
    }
    return EndGameUi(
        result = if (won) GameResult.VICTORY else GameResult.DEFEAT,
        roomsMine = 0, roomsTheirs = 0, rooms = emptyList(), totalPvMine = 0, totalPvTheirs = 0, decidedByPv = false, forfeitText = text,
    )
}

/** Affiche vedette d'une salle : le film ou la série qui a le plus de PV restants, tous camps confondus (égalité : le vôtre). Vrai = c'est le vôtre. */
private fun starOf(room: RoomUi): Pair<CardFaceUi, Boolean>? {
    val mine = room.mySlots.filterNotNull().filter { it.showsPv && it.pv > 0 }.map { it to true }
    val theirs = room.theirSlots.filterNotNull().filter { it.showsPv && it.pv > 0 }.map { it to false }
    return (mine + theirs).maxByOrNull { it.first.pv }
}


// --- Sélecteur de decks ----------------------------------------------------------------------

/** Fiche d'un deck pour le sélecteur : totaux des films et une ligne par carte (films puis personnes, par coût). */
internal fun deckOptionOf(deck: NamedDeck): DeckOption {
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
