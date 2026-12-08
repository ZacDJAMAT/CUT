package com.saturne.cut.ui.screens.battle

import com.saturne.cut.ui.components.battle.board.IMPACT_DELAY_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore

import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.MythicPower
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.card.CastingLinkUi
import com.saturne.cut.ui.components.battle.card.LinkBadgeUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.board.HandBonusUi
import com.saturne.cut.ui.components.battle.card.PersonBonusUi
import com.saturne.cut.ui.components.battle.board.RoomArt
import com.saturne.cut.ui.components.battle.card.SagaDetailUi
import com.saturne.cut.ui.components.battle.card.StickerKind
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.SEATS_PER_SIDE
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.TurnAct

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
): BattleTestUiState {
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

    return BattleTestUiState(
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
            .filter { s -> MoveValidator.canLeave(state, Side.A, from, s, config) && plan.moves.none { it.instanceId == s.card.instanceId } }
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

/** Affiche vedette d'une salle : le film ou la série qui a le plus de PV restants, tous camps confondus (égalité : le vôtre). Vrai = c'est le vôtre. */
private fun starOf(room: RoomUi): Pair<CardFaceUi, Boolean>? {
    val mine = room.mySlots.filterNotNull().filter { it.showsPv && it.pv > 0 }.map { it to true }
    val theirs = room.theirSlots.filterNotNull().filter { it.showsPv && it.pv > 0 }.map { it to false }
    return (mine + theirs).maxByOrNull { it.first.pv }
}

// --- Salles et cartes ------------------------------------------------------------------------

/** Bonus (ATK, PV) à faire flotter sur une carte au moment où une capacité mythique le lui donne. */
internal data class CardBoost(val atk: Int, val pv: Int)

/**
 * Effets visuels d'une capacité mythique, par instance de carte : [boosts] (chiffres flottants), [spotlight] (la carte qui s'active),
 * [spawned] (jetons créés), [moved] (cartes déplacées : salle d'origine moins salle d'arrivée), [ignited] (mythiques révélées),
 * [staged] (mythique en cours de présentation, dont le siège reste vide).
 */
internal class CardFx(
    val boosts: Map<Int, CardBoost> = emptyMap(),
    /** Délai (ms) avant que le bonus d'une carte jaillisse (vague qui la traverse) ; absent : tout de suite. */
    val boostDelays: Map<Int, Int> = emptyMap(),
    val spotlight: Int? = null,
    val spawned: Set<Int> = emptySet(),
    val moved: Map<Int, Int> = emptyMap(),
    val ignited: Set<Int> = emptySet(),
    val staged: Int? = null,
    /** Cartes de la salle figée par Temps figé. */
    val frozen: Set<Int> = emptySet(),
    /** Carte éliminée par Jeu mortel (id vers instant du tir, ms) : brisée par l'animation, pas encore marquée flop. */
    val eliminated: Map<Int, Int> = emptyMap(),
) {
    companion object { val NONE = CardFx() }
}

/**
 * [pending] : poses du joueur non résolues (carte, salle). [hits] : dégâts à faire flotter (instanceId vers montant, rejeu).
 * [fx] : effets visuels d'une capacité mythique à jouer sur les cartes (rejeu).
 */
internal fun roomsUi(
    state: BattleState,
    config: BattleConfig,
    pending: List<Pair<CardInstance, Int>> = emptyList(),
    hits: Map<Int, Int> = emptyMap(),
    fx: CardFx = CardFx.NONE,
    /** Cibles des poses en attente (Doublure) : carte posée vers carte flop remplacée. */
    replaces: Map<Int, Int> = emptyMap(),
    /** Déplacements en attente (Cinéma Ambulant) : les cartes sont montrées à leur arrivée, en pointillés. */
    moves: List<MoveCard> = emptyList(),
): List<RoomUi> {
    // Main affichée : les cartes déjà en attente de pose n'y figurent plus
    val hand = state.playerA.hand.filter { card -> pending.none { it.first.instanceId == card.instanceId } }
    val shifted = if (moves.isEmpty()) state else state.copy(rooms = RoomRules.moved(state.rooms, Side.A, moves))
    val camps = Camps(CampContext.of(state, Side.A), CampContext.of(state, Side.B), campWithPending(shifted, pending, replaces, config))
    return state.rooms.map {
        roomUi(
            it, state.turn, config, pending.filter { p -> p.second == it.index }.map { p -> p.first }, hits, fx, hand, camps,
            locked = MoveValidator.isRoomLocked(state, Side.A, it.index),
            chained = MoveValidator.isRoomLocked(state, Side.A, it.index) || MoveValidator.isRoomLocked(state, Side.B, it.index),
            replaces = replaces,
            finished = state.outcome != null,
            shifted = shifted.rooms[it.index],
            arrived = moves.filter { move -> move.toRoom == it.index }.mapTo(HashSet()) { move -> move.instanceId },
        )
    }
}

/** Vue de chaque camp sur tout le plateau ([preview] : camp A avec ses poses en attente), pour les capacités « toutes salles ». */
internal class Camps(val mine: CampContext, val theirs: CampContext, val preview: CampContext)

internal fun replacesOf(plan: TurnPlan): Map<Int, Int> =
    plan.placements.mapNotNull { p -> p.replaces?.let { p.instanceId to it } }.toMap()

/** Les sièges d'un camp une fois les poses en attente [cards] assises, comme le fera le moteur. */
private fun withPending(
    room: RoomState, side: Side, cards: List<CardInstance>, replaces: Map<Int, Int>, turn: Int, config: BattleConfig,
): List<SeatedCard> = cards.fold(room.seats(side)) { seats, card ->
    val at = RoomRules.seatFor(room.activeEffect, seats, card.def, replaces[card.instanceId], config) ?: seats.size
    RoomRules.seatAt(seats, at, SeatedCard(card, placedTurn = turn))
}

/** Camp A avec ses poses en attente, comme si elles étaient déjà sur le plateau. */
private fun campWithPending(
    state: BattleState, pending: List<Pair<CardInstance, Int>>, replaces: Map<Int, Int>, config: BattleConfig,
): CampContext {
    if (pending.isEmpty()) return CampContext.of(state, Side.A)
    val rooms = state.rooms.map { r ->
        val extra = pending.filter { it.second == r.index }.map { it.first }
        if (extra.isEmpty()) r else r.withSeats(Side.A, withPending(r, Side.A, extra, replaces, state.turn, config))
    }
    return CampContext.of(rooms, Side.A, state.playerA.globalAtkBonus, state.playerA.globalPvBonus)
}

private fun roomUi(
    room: RoomState, turn: Int, config: BattleConfig, pending: List<CardInstance>, hits: Map<Int, Int>, fx: CardFx,
    hand: List<CardInstance>, camps: Camps, locked: Boolean, chained: Boolean, replaces: Map<Int, Int>, finished: Boolean,
    /** La salle une fois vos déplacements en attente faits, et les cartes qui y arrivent. */
    shifted: RoomState = room, arrived: Set<Int> = emptySet(),
): RoomUi {
    val info = RoomInfo.of(room.effect, config.roomValues)
    val mine = sideView(room, Side.A, turn, config, emptyList(), hits, fx, camps.mine)
    val theirs = sideView(room, Side.B, turn, config, emptyList(), hits, fx, camps.theirs)
    val settled = if (shifted === room || shifted == room) mine else sideView(shifted, Side.A, turn, config, emptyList(), hits, fx, camps.preview)
    val preview = if (pending.isEmpty() && arrived.isEmpty()) null
    else sideView(shifted, Side.A, turn, config, pending, hits, fx, camps.preview, replaces, arrived)
    // Les cartes déjà là gardent leurs chiffres réels ; une pose qui remplace un flop le garde dessous, en coin
    val myFaces = if (preview == null) settled.faces else {
        val waiting = pending.mapTo(HashSet()) { it.instanceId.toString() }
        val moved = arrived.mapTo(HashSet()) { it.toString() }
        preview.faces.mapIndexed { i, face ->
            when (face.id) {
                in waiting -> face.copy(covering = settled.faces.getOrNull(i))
                in moved -> face
                else -> settled.faces.getOrNull(i) ?: face
            }
        }
    }
    val replaceable = if (room.activeEffect != RoomEffect.UNDERSTUDY) emptySet() else {
        myFaces.filter { it.status == CardStatus.FLOP }.mapTo(HashSet()) { it.id }
    }
    val capacity = RoomRules.seatCount(room.activeEffect, config)
    return RoomUi(
        index = room.index,
        art = if (room.revealed) RoomArt.valueOf(room.effect.name) else RoomArt.HIDDEN,
        name = if (room.revealed) info.cinemaName else "Salle Mystère",
        effectText = if (room.revealed) info.effectText.removePrefix("${info.cinemaName} : ") else "",
        shortEffect = if (room.revealed) info.shortText else "",
        revealTurn = RoomInfo.revealTurn(room.index, config),
        revealed = room.revealed,
        effectSpent = room.revealed && RoomRules.isEffectSpent(room.effect, turn, finished, config),
        // Salle Intimiste : les cartes en trop (flop à la révélation) restent visibles
        theirSlots = List(maxOf(capacity, theirs.faces.size)) { theirs.faces.getOrNull(it) },
        mySlots = List(maxOf(capacity, myFaces.size)) { myFaces.getOrNull(it) },
        lobby = room.activeEffect == RoomEffect.LOBBY,
        scoredByAtk = room.activeEffect == RoomEffect.BOX_OFFICE,
        theirPv = theirs.pv, theirAtk = theirs.atk, myPv = mine.pv, myAtk = mine.atk,
        previewPv = preview?.pv ?: settled.pv.takeIf { settled !== mine }, previewAtk = preview?.atk ?: settled.atk.takeIf { settled !== mine },
        handBonuses = if (room.revealed) handBonuses(room.effect, hand, config) else emptyList(),
        synergyHints = synergyHints(room, turn, config, pending, hand),
        locked = locked,
        chained = chained,
        replaceable = replaceable,
        totalsBefore = if (mine.delayMillis == 0 && theirs.delayMillis == 0) null else RoomTotalsBefore(
            myPv = mine.pvBefore, myAtk = mine.atkBefore, theirPv = theirs.pvBefore, theirAtk = theirs.atkBefore,
            delayMillis = maxOf(mine.delayMillis, theirs.delayMillis),
        ),
    )
}

/**
 * Cartes de la main qui activent une synergie si on les pose dans cette salle : saga (un autre film de la saga y est déjà, vivant, de votre camp)
 * ou lien de casting (une personne avec un film de la salle qui lui est lié). [pending] : vos poses en attente dans cette salle.
 * Les valeurs viennent du moteur ([AuraCalculator]).
 */
private fun synergyHints(room: RoomState, turn: Int, config: BattleConfig, pending: List<CardInstance>, hand: List<CardInstance>): List<HandBonusUi> {
    val mine = room.seats(Side.A) + pending.map { SeatedCard(it, 0, false) }
    val films = mine.filter { !it.flopped }.mapNotNull { it.card.def as? FilmDef }
    return hand.mapNotNull { card ->
        val id = card.instanceId.toString()
        when (val def = card.def) {
            is FilmDef -> {
                if (def.sagaId == null) return@mapNotNull null
                val seats = mine + SeatedCard(card, 0, false)
                val partners = AuraCalculator.sagaPartners(seats, seats.lastIndex, def, config.sagaValues.maxPartners)
                if (partners == 0) null
                else HandBonusUi(id, displayName(def), "Saga : +${AuraCalculator.sagaAtk(def, partners, config, room.activeEffect)} ATK, +${AuraCalculator.sagaPv(def, partners, config, room.activeEffect)} PV", true)
            }
            is PersonDef -> {
                if (room.activeEffect == RoomEffect.SILENT_FILM) return@mapNotNull null
                val linked = films.firstOrNull { it.id in def.castingLinks } ?: return@mapNotNull null
                HandBonusUi(id, displayName(def), "Lien de casting : ×${AuraCalculator.multiplier(def, linked, room.activeEffect, turn, config)}", true)
            }
        }
    }
}

/** Cartes de la main que l'effet de la salle touche si elles sont posées ici. */
private fun handBonuses(effect: RoomEffect, hand: List<CardInstance>, config: BattleConfig): List<HandBonusUi> =
    hand.mapNotNull { card ->
        RoomInfo.cardBonus(effect, card.def, config.roomValues)?.let { bonus ->
            HandBonusUi(card.instanceId.toString(), displayName(card.def), bonus.label, bonus.positive)
        }
    }

/** [atkBefore] et [pvBefore] : totaux d'avant l'effet en cours ; [delayMillis] : instant où il touche ce camp (0 : aucun effet sur les stats). */
private class SideView(val faces: List<CardFaceUi>, val atk: Int, val pv: Int, val atkBefore: Int = atk, val pvBefore: Int = pv, val delayMillis: Int = 0)

/** Film factice sans lien de casting, pour le multiplicateur de base quand aucun film vivant n'est présent. */
private val noFilm = FilmDef("", "", CardRarity.COMMON, 0, CardKind.MOVIE, 0, 0)

/** [extra] : cartes ajoutées virtuellement (aperçu des poses en attente), jamais présentes dans l'état du moteur. */
private fun sideView(
    room: RoomState, side: Side, turn: Int, config: BattleConfig, extra: List<CardInstance>, hits: Map<Int, Int>,
    fx: CardFx, camp: CampContext, replaces: Map<Int, Int> = emptyMap(), arrived: Set<Int> = emptySet(),
): SideView {
    val seats = if (extra.isEmpty()) room.seats(side) else withPending(room, side, extra, replaces, turn, config)
    val waiting = extra.mapTo(HashSet()) { it.instanceId }
    waiting += arrived
    val atk = IntArray(seats.size)
    val pv = IntArray(seats.size)
    val effect = room.activeEffect
    AuraCalculator.compute(seats, effect, turn, config, atk, pv, opponents = room.seats(side.opponent), roomIndex = room.index, camp = camp)
    val livingFilms = seats.mapNotNull { s -> (s.card.def as? FilmDef)?.takeIf { !s.flopped } }
    var totalAtk = 0
    var totalPv = 0
    var totalAtkBefore = 0
    var totalPvBefore = 0
    var statsDelay = 0
    val faces = seats.mapIndexed { i, s ->
        val def = s.card.def
        val status = when {
            s.flopped -> CardStatus.FLOP
            s.card.instanceId in waiting -> CardStatus.PENDING
            else -> CardStatus.ALIVE
        }
        when (def) {
            is PersonDef -> {
                val multiplier = livingFilms.ifEmpty { listOf(noFilm) }
                    .maxOf { AuraCalculator.multiplier(def, it, effect, turn, config) }
                val active = effect != RoomEffect.SILENT_FILM && !s.flopped
                personFace(s.card, status, multiplier, active, AuraCalculator.personBonus(def, effect, config))
            }
            is FilmDef -> if (side == Side.B && PlayerView.isCassetteHidden(turn, s)) {
                // Cassette retrouvée adverse : ni identité ni stats, et elle ne compte pas dans les totaux affichés
                hiddenFace(s.card, status)
            } else {
                val remaining = if (s.flopped) 0 else (pv[i] - s.damage).coerceAtLeast(0)
                totalAtk += atk[i]
                totalPv += remaining
                val id = s.card.instanceId
                val hit = hits[id] ?: 0
                val boost = fx.boosts[id]
                // Stats d'avant l'effet : la carte les montre jusqu'à l'arrivée de l'onde (dégâts) ou de la vague (bonus)
                val pvBefore = when {
                    hit > 0 && !s.flopped -> (pv[i] - (s.damage - hit)).coerceAtLeast(0)
                    boost != null && boost.pv != 0 -> (remaining - boost.pv).coerceAtLeast(0)
                    else -> null
                }
                val atkBefore = boost?.atk?.takeIf { it != 0 }?.let { atk[i] - it }
                val statsDelayMillis = if (hit > 0) IMPACT_DELAY_MILLIS.toInt() else fx.boostDelays[id] ?: 0
                totalAtkBefore += atkBefore ?: atk[i]
                totalPvBefore += pvBefore ?: remaining
                if (atkBefore != null || pvBefore != null) statsDelay = maxOf(statsDelay, statsDelayMillis)
                CardFaceUi(
                    id = s.card.instanceId.toString(), title = displayName(def), posterPath = CardVisuals.find(def.id)?.imagePath,
                    figurine = def === TokenDefs.FIGURINE, navet = def === TokenDefs.NAVET,
                    shielded = def.ability == MythicAbility.SANS_PELLICULE && !s.flopped,
                    cost = def.cost, kind = def.kind, rarity = def.rarity,
                    atk = atk[i], pv = remaining, pvMax = if (s.flopped) def.pv else pv[i], status = status,
                    hitAmount = hits[s.card.instanceId] ?: 0,
                    boostAtk = fx.boosts[s.card.instanceId]?.atk ?: 0, boostPv = fx.boosts[s.card.instanceId]?.pv ?: 0,
                    boostDelayMillis = fx.boostDelays[id] ?: 0,
                    atkBefore = atkBefore,
                    pvBefore = pvBefore,
                    statsDelayMillis = statsDelayMillis,
                    spotlight = s.card.instanceId == fx.spotlight,
                    spawned = s.card.instanceId in fx.spawned, movedFrom = fx.moved[s.card.instanceId] ?: 0,
                    igniting = s.card.instanceId in fx.ignited,
                    onStage = s.card.instanceId == fx.staged,
                    powerActive = s.card.instanceId !in waiting && MythicPower.isActive(seats, i, room.seats(side.opponent), effect, turn, pv, camp, room.index, config),
                    atkBase = def.atk, costBase = def.cost, pvBase = def.pv,
                    stickers = if (s.flopped) emptyList() else stickersFor(def, seats, i, effect, config),
                )
            }
        }
    }
    // Temps figé : toutes les cartes de la salle concernée, quel que soit leur type
    val marked = if (fx.frozen.isEmpty() && fx.eliminated.isEmpty()) faces else faces.map {
        val id = it.id.toIntOrNull()
        if (id in fx.frozen) it.copy(frozen = true) else fx.eliminated[id]?.let { shoot -> it.copy(eliminatedAtMs = shoot) } ?: it
    }
    // Grand Écran : le total de la salle montre l'ATK qui frappera vraiment, les cartes gardent la leur
    val factor = if (effect == RoomEffect.BIG_SCREEN) config.roomValues.bigScreenDamageFactor else 1
    return SideView(marked, totalAtk * factor, totalPv, totalAtkBefore * factor, totalPvBefore, statsDelay)
}

/** Face d'une carte adverse cachée : seul le coût est connu. */
private fun hiddenFace(card: CardInstance, status: CardStatus): CardFaceUi = CardFaceUi(
    id = card.instanceId.toString(), title = "Carte cachée", posterPath = null, cost = card.def.cost, kind = CardKind.MOVIE,
    rarity = CardRarity.COMMON, atk = 0, pv = 0, pvMax = 0, status = status, hidden = true,
)

/**
 * Autocollants d'un film ou d'une série du plateau : un popcorn par partenaire de saga compté par le moteur, puis une étoile par acteur
 * et un mégaphone par réalisateur de la salle liés à cette œuvre (dans l'ordre des sièges). Les personnes sont inactives en Film Muet.
 */
private fun stickersFor(def: FilmDef, seats: List<SeatedCard>, index: Int, effect: RoomEffect, config: BattleConfig): List<StickerKind> {
    val partners = if (def.sagaId == null) 0 else AuraCalculator.sagaPartners(seats, index, def, config.sagaValues.maxPartners)
    val casting = if (effect == RoomEffect.SILENT_FILM) emptyList() else seats.mapNotNull { seat ->
        (seat.card.def as? PersonDef)?.takeIf { !seat.flopped && def.id in it.castingLinks }
    }.map { if (it.kind == CardKind.ACTOR) StickerKind.STAR else StickerKind.MEGAPHONE }
    return List(partners) { StickerKind.POPCORN } + casting
}

/** [bonus] : bonus avant multiplicateur, supplément de salle compris. */
private fun personFace(
    card: CardInstance, status: CardStatus, multiplier: Int, active: Boolean, bonus: Int = (card.def as PersonDef).bonus,
): CardFaceUi {
    val def = card.def as PersonDef
    val stat = if (def.kind == CardKind.ACTOR) StatKind.ATK else StatKind.PV
    val value = if (active) bonus * multiplier else 0
    return CardFaceUi(
        id = card.instanceId.toString(), title = displayName(def), posterPath = CardVisuals.find(def.id)?.imagePath,
        cost = def.cost, kind = def.kind, rarity = def.rarity,
        atk = if (stat == StatKind.ATK) value else 0,
        pv = if (stat == StatKind.PV) value else 0,
        pvMax = if (stat == StatKind.PV) value else 0,
        status = status,
        personBonus = PersonBonusUi(bonus, multiplier, stat, active),
        atkBase = if (stat == StatKind.ATK) def.bonus else 0,
        costBase = def.cost,
    )
}

/** Carte de la main : stats de base (pas de bonus tant qu'elle n'est pas posée). */
internal fun handFace(card: CardInstance): CardFaceUi = when (val def = card.def) {
    is FilmDef -> CardFaceUi(
        card.instanceId.toString(), displayName(def), CardVisuals.find(def.id)?.imagePath, def.cost, def.kind, def.rarity,
        def.atk, def.pv, def.pv, atkBase = def.atk, costBase = def.cost,
    )
    is PersonDef -> personFace(card, CardStatus.ALIVE, 1, true)
}

// --- Fiche détaillée --------------------------------------------------------------------------

/** Explique un multiplicateur de personne : « ×2 (1 de base + 1 lien de casting) ». Le résultat vient du moteur. */
internal fun multiplierExplanation(link: Boolean, lastDay: Boolean, openCasting: Boolean, openBonus: Int, finalMultiplier: Int, max: Int): String {
    val parts = ArrayList<String>()
    parts += "1 de base"
    var raw = 1
    if (link) { parts += "1 lien de casting"; raw += 1 }
    if (lastDay) { parts += "1 dernier jour"; raw += 1 }
    if (openCasting) { parts += "$openBonus Casting Ouvert"; raw += openBonus }
    val capped = if (raw > finalMultiplier) ", plafonné à ×$max" else ""
    return "×$finalMultiplier (${parts.joinToString(" + ")}$capped)"
}

private fun roleLabel(kind: CardKind) = if (kind == CardKind.ACTOR) "acteur" else "réalisateur"
private fun statLabel(kind: CardKind) = if (kind == CardKind.ACTOR) "ATK" else "PV"

/** Titre d'une œuvre liée par un lien de casting (id du catalogue vers titre réel). */
private fun linkTitle(id: String): String = CardVisuals.find(id)?.title ?: id

/** Carte liée (lien de casting ou film de saga) : titre, affiche, type, emplacement et bonus en pastilles. */
private fun castingLink(id: String, location: String? = null, badges: List<LinkBadgeUi> = emptyList(), inDeck: Boolean = false) = CastingLinkUi(
    linkTitle(id), CardVisuals.find(id)?.imagePath, CardVisuals.find(id)?.kind?.label.orEmpty(), location, badges, inDeck,
)

/** Ligne de lien pour la carte [defId] : son emplacement (« DECK » si elle est en pioche, alors grisée) et ses [badges]. */
private fun linkRow(state: BattleState, plan: TurnPlan, defId: String, badges: List<LinkBadgeUi>): CastingLinkUi {
    val room = whereIs(state, plan, defId)
    return castingLink(defId, locationLabel(room), badges, inDeck = room == DECK)
}

/** Emplacement de la main, valeur de [locationLabel] ; les salles ont leur index. */
private const val HAND = -1

/** Valeur de [whereIs] pour une carte encore dans votre pioche. */
private const val DECK = -2
private const val DECK_LABEL = "DECK"

/** Index de salle où se trouve la carte [defId] (vos poses en attente comprises), [HAND] si en main, [DECK] si en pioche, null si absente ou flop. */
private fun whereIs(state: BattleState, plan: TurnPlan, defId: String): Int? {
    plan.placements.firstOrNull { p -> state.playerA.hand.any { it.instanceId == p.instanceId && it.def.id == defId } }?.let { return it.roomIndex }
    if (state.playerA.hand.any { it.def.id == defId }) return HAND
    state.rooms.firstOrNull { r -> Side.entries.any { s -> r.seats(s).any { it.card.def.id == defId && !it.flopped } } }?.let { return it.index }
    return if (state.playerA.deck.any { it.def.id == defId }) DECK else null
}

/** « MAIN », « SALLE n » ou « DECK » ; null si la carte n'est pas dans la partie. */
private fun locationLabel(room: Int?): String? = when (room) {
    null -> null
    HAND -> "MAIN"
    DECK -> DECK_LABEL
    else -> "SALLE ${room + 1}"
}

/** Emplacement de la carte de la fiche ([instanceId]) : main, salle (pose en attente comprise), null si elle n'est pas en jeu. */
private fun selfLocation(state: BattleState, plan: TurnPlan, instanceId: Int): String? {
    plan.placements.firstOrNull { it.instanceId == instanceId }?.let { return locationLabel(it.roomIndex) }
    if (state.playerA.hand.any { it.instanceId == instanceId }) return locationLabel(HAND)
    val room = state.rooms.firstOrNull { r -> Side.entries.any { s -> r.seats(s).any { it.card.instanceId == instanceId } } }
    return locationLabel(room?.index)
}

/** Effet de la salle [room] (neutre si la carte n'est pas dans une salle). */
private fun effectAt(state: BattleState, room: Int?): RoomEffect = state.rooms.firstOrNull { it.index == room }?.activeEffect ?: RoomEffect.NEUTRAL

/** Cartes qui comptent dans la partie : votre main et les salles des deux camps, flops exclus. */
private fun inGame(state: BattleState): List<CardDef> =
    state.playerA.hand.map { it.def } + state.rooms.flatMap { r -> Side.entries.flatMap { s -> r.seats(s).filter { !it.flopped }.map { it.card.def } } }

/** Bonus qu'un lien de casting donne à [film] : ATK ou PV de la personne, multiplié comme au moteur. Vide en Film Muet. */
private fun linkBadges(person: PersonDef, film: FilmDef, effect: RoomEffect, turn: Int, config: BattleConfig): List<LinkBadgeUi> {
    if (effect == RoomEffect.SILENT_FILM) return emptyList()
    val gain = AuraCalculator.personBonus(person, effect, config) * AuraCalculator.multiplier(person, film, effect, turn, config)
    return listOf(LinkBadgeUi(if (person.kind == CardKind.ACTOR) StatKind.ATK else StatKind.PV, gain))
}

/** Cartes de la partie et de votre pioche : celles en jeu d'abord, la pioche ensuite (voir [linkRow]). */
private fun linkable(state: BattleState): List<CardDef> = inGame(state) + state.playerA.deck.map { it.def }

/** Films de votre pioche de la saga de [def] (hors ceux déjà comptés [inPlay]) : partenaires grisés, sans effet tant qu'ils ne sont pas en salle. */
private fun deckPartnersOf(state: BattleState, def: FilmDef, inPlay: List<FilmDef>): List<FilmDef> {
    val sagaId = def.sagaId ?: return emptyList()
    return state.playerA.deck.mapNotNull { it.def as? FilmDef }
        .filter { it.sagaId == sagaId && it.id != def.id && inPlay.none { p -> p.id == it.id } }
        .distinctBy { it.id }
}

/** Personnes de la partie et de la pioche liées à [film] par un lien de casting réel, avec leur emplacement et le bonus du lien pour ce film. */
private fun linkedPersonsInGame(state: BattleState, plan: TurnPlan, film: FilmDef, config: BattleConfig): List<CastingLinkUi> {
    val effect = effectAt(state, whereIs(state, plan, film.id))
    return linkable(state).filterIsInstance<PersonDef>().filter { film.id in it.castingLinks }.distinctBy { it.id }
        .map { p -> linkRow(state, plan, p.id, linkBadges(p, film, effect, state.turn, config)) }
        .sortedBy { it.inDeck }
}

/** Films et séries de la partie et de la pioche liés à [person] par un lien de casting réel, avec leur emplacement et le bonus du lien. */
private fun linkedFilmsInGame(state: BattleState, plan: TurnPlan, person: PersonDef, config: BattleConfig): List<CastingLinkUi> =
    linkable(state).filterIsInstance<FilmDef>().filter { it.id in person.castingLinks }.distinctBy { it.id }
        .map { film -> linkRow(state, plan, film.id, linkBadges(person, film, effectAt(state, whereIs(state, plan, film.id)), state.turn, config)) }
        .sortedBy { it.inDeck }

/**
 * Section Saga de la fiche d'un film de saga ; null sans saga. [partners] : les autres films de la saga dans la salle, [location] : leur salle
 * (nul en main). [deckPartners] : ceux de votre pioche, listés après et grisés. Seuls les partenaires en salle comptent pour le bonus ;
 * les pastilles suivent le même rang (au plus [maxPartners]).
 */
private fun sagaDetail(
    def: FilmDef, partners: List<FilmDef>, deckPartners: List<FilmDef>, location: String?, config: BattleConfig,
    effect: RoomEffect = RoomEffect.NEUTRAL,
): SagaDetailUi? {
    if (def.sagaId == null) return null
    val values = config.sagaValues
    val counted = minOf(partners.size, values.maxPartners)
    val rows = partners.map { it to location } + deckPartners.map { it to DECK_LABEL }
    val atkPerPartner = AuraCalculator.sagaAtk(def, 1, config, effect)
    val pvPerPartner = AuraCalculator.sagaPv(def, 1, config, effect)
    return SagaDetailUi(
        name = def.sagaName,
        atkPerPartner = atkPerPartner, pvPerPartner = pvPerPartner, maxPartners = values.maxPartners,
        bonusAtk = atkPerPartner * counted, bonusPv = pvPerPartner * counted,
        partners = rows.mapIndexed { i, (f, where) ->
            val badges = if (i < values.maxPartners) {
                listOf(LinkBadgeUi(StatKind.ATK, atkPerPartner), LinkBadgeUi(StatKind.PV, pvPerPartner))
            } else {
                emptyList()
            }
            CastingLinkUi(displayName(f), CardVisuals.find(f.id)?.imagePath, f.kind.label, where, badges, inDeck = where == DECK_LABEL)
        },
    )
}

/**
 * Fiche d'une carte : en main, posée (en attente ou résolue), de l'un ou l'autre camp. null si la carte est inconnue.
 * ATK = base + bonus, PV = max − dégâts, multiplicateurs détaillés personne par personne.
 */
fun cardDetail(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? {
    // Cassette retrouvée adverse : la fiche ne révèle rien
    val hidden = state.rooms.flatMap { it.seatsB }.firstOrNull { it.card.instanceId == instanceId && PlayerView.isCassetteHidden(state.turn, it) }
    if (hidden != null) {
        return CardDetailUi(
            hiddenFace(hidden.card, if (hidden.flopped) CardStatus.FLOP else CardStatus.ALIVE), null, atkBase = 0, atkBonus = 0,
            bonusLines = listOf("Carte cachée : son identité et ses stats se révèlent à la fin du tour ${PlayerView.CASSETTE_HIDDEN_UNTIL_TURN}."),
        )
    }
    return cardDetailVisible(state, config, plan, instanceId)
}

private fun cardDetailVisible(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? =
    detailOf(state, config, plan, instanceId)?.copy(
        location = selfLocation(state, plan, instanceId),
        mythic = mythicDetail(state, instanceId),
    )

/** Titre du mythe et capacité d'une carte mythique (sur le plateau, en main ou en attente de pose) ; nul pour les autres. */
internal fun mythicDetail(state: BattleState, instanceId: Int): MythicDetailUi? {
    val card = state.rooms.flatMap { it.seatsA + it.seatsB }.map { it.card }.firstOrNull { it.instanceId == instanceId }
        ?: (state.playerA.hand + state.playerB.hand).firstOrNull { it.instanceId == instanceId }
    val def = card?.def as? FilmDef ?: return null
    val ability = def.ability ?: return null
    return MythicDetailUi(def.mythicTitle, ability.label, ability.text)
}

private fun detailOf(state: BattleState, config: BattleConfig, plan: TurnPlan, instanceId: Int): CardDetailUi? {
    val pendingRoom = plan.placements.firstOrNull { it.instanceId == instanceId }?.roomIndex
    if (pendingRoom != null) {
        val extras = plan.placements.filter { it.roomIndex == pendingRoom }
            .mapNotNull { p -> state.playerA.hand.firstOrNull { it.instanceId == p.instanceId } }
        if (extras.none { it.instanceId == instanceId }) return null
        return seatedDetail(state, config, plan, state.rooms[pendingRoom], Side.A, extras, instanceId)
    }
    for (room in state.rooms) for (side in Side.entries) {
        if (room.seats(side).any { it.card.instanceId == instanceId }) return seatedDetail(state, config, plan, room, side, emptyList(), instanceId)
    }
    // Carte de la main adverse : à découvert (Fuite de Scénario) ou révélée par Premiers mots
    val visible = if (state.handsExposed) state.playerB.hand
    else listOfNotNull(state.playerA.seenOpponentCard?.let { id -> state.playerB.hand.firstOrNull { it.instanceId == id } })
    val inHand = (state.playerA.hand + visible).firstOrNull { it.instanceId == instanceId } ?: return null
    return handDetail(inHand, state, plan, config)
}

private fun signed(n: Int): String = if (n > 0) "+$n" else n.toString()

/** Ligne de fiche « source : +x ATK, +y PV » (les valeurs nulles sont omises), ou null si la source n'apporte rien. */
private fun statLine(source: String, atk: Int, pv: Int): String? {
    val parts = listOfNotNull(
        if (atk != 0) "${signed(atk)} ATK" else null,
        if (pv != 0) "${signed(pv)} PV" else null,
    )
    return if (parts.isEmpty()) null else "$source : ${parts.joinToString(", ")}"
}

/** La même carte, sans capacité ni modificateur posé par une capacité. */
private fun SeatedCard.withoutPower(): SeatedCard {
    val film = card.def as? FilmDef ?: return this
    return copy(card = CardInstance(card.instanceId, film.copy(ability = null)), atkMod = 0, pvMod = 0)
}

private fun handDetail(card: CardInstance, state: BattleState, plan: TurnPlan, config: BattleConfig): CardDetailUi {
    val face = handFace(card)
    val visual = CardVisuals.find(card.def.id)
    return when (val def = card.def) {
        is FilmDef -> CardDetailUi(
            face, visual?.releaseYear, atkBase = def.atk, atkBonus = 0,
            bonusLines = listOf("Posée dans une salle, elle peut recevoir des bonus : personnes de sa salle et effet de salle."),
            castingLinks = linkedPersonsInGame(state, plan, def, config),
            saga = sagaDetail(def, emptyList(), deckPartnersOf(state, def, emptyList()), location = null, config = config),
        )
        is PersonDef -> CardDetailUi(
            face, visual?.releaseYear, atkBase = def.bonus, atkBonus = 0,
            bonusLines = listOf(
                "Posée dans une salle : +${def.bonus} ${statLabel(def.kind)} de base à tous vos films et séries de cette salle.",
                "Multiplicateur : ×1 de base, +1 avec un vrai lien de casting, +1 au dernier jour, ×${config.maxPersonMultiplier} au maximum.",
            ),
            castingLinks = linkedFilmsInGame(state, plan, def, config),
        )
    }
}

private fun seatedDetail(
    state: BattleState, config: BattleConfig, plan: TurnPlan, room: RoomState, side: Side, extra: List<CardInstance>, instanceId: Int,
): CardDetailUi {
    val turn = state.turn
    val effect = room.activeEffect
    val seats = withPending(room, side, extra, replacesOf(plan), turn, config)
    val idx = seats.indexOfFirst { it.card.instanceId == instanceId }
    val seat = seats[idx]
    val def = seat.card.def
    val camp = if (extra.isEmpty()) CampContext.of(state, side) else campWithPending(state, plan.placements.mapNotNull { p ->
        state.playerA.hand.firstOrNull { it.instanceId == p.instanceId }?.let { it to p.roomIndex }
    }, replacesOf(plan), config)
    val face = sideView(room, side, turn, config, extra, emptyMap(), CardFx.NONE, camp, replacesOf(plan)).faces[idx]
    val atk = IntArray(seats.size)
    val pv = IntArray(seats.size)
    AuraCalculator.compute(seats, effect, turn, config, atk, pv, opponents = room.seats(side.opponent), roomIndex = room.index, camp = camp)
    val info = RoomInfo.of(room.effect, config.roomValues)
    val year = CardVisuals.find(def.id)?.releaseYear
    val silent = effect == RoomEffect.SILENT_FILM
    val lastDay = AuraCalculator.isLastDay(effect, turn, config)
    val open = effect == RoomEffect.OPEN_CASTING
    val openBonus = config.roomValues.openCastingMultiplierBonus
    fun explain(person: PersonDef, film: FilmDef): String = multiplierExplanation(
        film.id in person.castingLinks, lastDay, open, openBonus,
        AuraCalculator.multiplier(person, film, effect, turn, config), config.maxPersonMultiplier,
    )

    return when (def) {
        is FilmDef -> {
            if (seat.flopped) {
                return CardDetailUi(
                    face, year, atkBase = 0, atkBonus = 0,
                    bonusLines = listOf("FLOP : la carte garde sa place mais ne compte plus (ATK 0, PV 0)."),
                    baseFace = handFace(seat.card),
                )
            }
            // Même calcul sans aucune capacité : l'écart avec les stats réelles est la part des pouvoirs mythiques
            val plainAtk = IntArray(seats.size)
            val plainPv = IntArray(seats.size)
            AuraCalculator.compute(
                seats.map { it.withoutPower() }, effect, turn, config, plainAtk, plainPv,
                opponents = room.seats(side.opponent).map { it.withoutPower() }, roomIndex = room.index,
                camp = camp.copy(globalAtkBonus = 0, globalPvBonus = 0),
            )
            val plainDef = def.copy(ability = null)
            val lines = ArrayList<String>()
            var fromActors = 0
            var fromDirectors = 0
            if (silent && seats.any { it.card.def is PersonDef }) lines += "Film Muet : les bonus des personnes sont désactivés dans cette salle."
            if (!silent) for (s in seats) {
                val p = s.card.def as? PersonDef ?: continue
                if (s.flopped) continue
                val m = AuraCalculator.multiplier(p, plainDef, effect, turn, config)
                val bonus = AuraCalculator.personBonus(p, effect, config)
                val gain = bonus * m
                if (p.kind == CardKind.ACTOR) fromActors += gain else fromDirectors += gain
                lines += "${displayName(p)} (${roleLabel(p.kind)}) : +$bonus ${statLabel(p.kind)} ${explain(p, def)} = +$gain ${statLabel(p.kind)}"
            }
            val partnerFilms = seats.filterIndexed { j, s -> j != idx && !s.flopped }.mapNotNull { it.card.def as? FilmDef }.filter { it.sagaId == def.sagaId }
            val saga = sagaDetail(def, partnerFilms, deckPartnersOf(state, def, partnerFilms), location = "SALLE ${room.index + 1}", config = config, effect = effect)
            val atkBonus = atk[idx] - def.atk
            val pvBonus = pv[idx] - def.pv
            val sagaAtkGain = saga?.bonusAtk ?: 0
            val sagaPvGain = saga?.bonusPv ?: 0
            if (sagaAtkGain > 0 || sagaPvGain > 0) lines += "Saga : +$sagaAtkGain ATK, +$sagaPvGain PV"
            statLine("Salle ${info.cinemaName}", plainAtk[idx] - def.atk - fromActors - sagaAtkGain, plainPv[idx] - def.pv - fromDirectors - sagaPvGain)
                ?.let { lines += it }
            statLine("Pouvoirs mythiques", atk[idx] - plainAtk[idx], pv[idx] - plainPv[idx])?.let { lines += it }
            CardDetailUi(
                face, year, atkBase = def.atk, atkBonus = atkBonus, pvBase = def.pv, bonusLines = lines,
                castingLinks = linkedPersonsInGame(state, plan, def, config), saga = saga, baseFace = handFace(seat.card),
            )
        }
        is PersonDef -> {
            if (seat.flopped) {
                return CardDetailUi(
                    face, year, atkBase = 0, atkBonus = 0,
                    bonusLines = listOf("FLOP : la carte garde sa place et ne donne plus de bonus."), baseFace = handFace(seat.card),
                )
            }
            val lines = ArrayList<String>()
            val films = seats.filter { it.card.def is FilmDef && !it.flopped }.map { it.card.def as FilmDef }
            when {
                silent -> lines += "Film Muet : le bonus de cette personne est désactivé dans cette salle."
                films.isEmpty() -> {
                    lines += "Aucun film ni série vivant de ce côté : le bonus attend un film ou une série."
                    lines += "Multiplicateur de base : ${multiplierExplanation(false, lastDay, open, openBonus, AuraCalculator.multiplier(def, noFilm, effect, turn, config), config.maxPersonMultiplier)}"
                }
                else -> films.forEach { f ->
                    val m = AuraCalculator.multiplier(def, f, effect, turn, config)
                    lines += "${displayName(f)} : ${explain(def, f)} = +${AuraCalculator.personBonus(def, effect, config) * m} ${statLabel(def.kind)}"
                }
            }
            val links = linkedFilmsInGame(state, plan, def, config)
            CardDetailUi(face, year, atkBase = def.bonus, atkBonus = 0, bonusLines = lines, castingLinks = links, baseFace = handFace(seat.card))
        }
    }
}
