package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.CampContext
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.engine.MythicPower
import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.battle.StatKind
import com.saturne.cut.ui.components.battle.board.HandBonusUi
import com.saturne.cut.ui.components.battle.board.IMPACT_DELAY_MILLIS
import com.saturne.cut.ui.components.battle.board.RoomArt
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.card.CardStatus
import com.saturne.cut.ui.components.battle.card.PersonBonusUi
import com.saturne.cut.ui.components.battle.card.StickerKind

/*
 * Salles et faces de cartes du plateau, vues du camp A : totaux, aperçu des poses en attente, effets visuels des capacités.
 * Fonctions pures : les ATK/PV effectifs viennent de [AuraCalculator], les textes de salle de [RoomInfo].
 */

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
            // Porte fermée : le verrou vaut pour les deux camps, les chaînes restent tant qu'il tient
            locked = MoveValidator.isRoomLocked(state, it.index),
            chained = MoveValidator.isRoomLocked(state, it.index),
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
internal fun withPending(
    room: RoomState, side: Side, cards: List<CardInstance>, replaces: Map<Int, Int>, turn: Int, config: BattleConfig,
): List<SeatedCard> = cards.fold(room.seats(side)) { seats, card ->
    val at = RoomRules.seatFor(room.activeEffect, seats, card.def, replaces[card.instanceId], config) ?: seats.size
    RoomRules.seatAt(seats, at, SeatedCard(card, placedTurn = turn))
}

/** Camp A avec ses poses en attente, comme si elles étaient déjà sur le plateau. */
internal fun campWithPending(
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
internal class SideView(val faces: List<CardFaceUi>, val atk: Int, val pv: Int, val atkBefore: Int = atk, val pvBefore: Int = pv, val delayMillis: Int = 0)

/** Film factice sans lien de casting, pour le multiplicateur de base quand aucun film vivant n'est présent. */
internal val noFilm = FilmDef("", "", CardRarity.COMMON, 0, CardKind.MOVIE, 0, 0)

/** [extra] : cartes ajoutées virtuellement (aperçu des poses en attente), jamais présentes dans l'état du moteur. */
internal fun sideView(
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
internal fun hiddenFace(card: CardInstance, status: CardStatus): CardFaceUi = CardFaceUi(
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
