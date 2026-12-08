package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardStolen
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.ui.components.battle.board.RoomTotalsBefore
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.INTERMISSION_SWAP_MILLIS
import com.saturne.cut.ui.components.battle.effects.IntermissionUi
import com.saturne.cut.ui.components.battle.effects.PIRACY_MILLIS
import com.saturne.cut.ui.components.battle.effects.PiracyUi
import com.saturne.cut.ui.components.battle.effects.REMAKE_SWAP_MILLIS
import com.saturne.cut.ui.components.battle.effects.RemakeUi
import com.saturne.cut.ui.components.battle.effects.ReplacedSeat
import com.saturne.cut.ui.components.battle.effects.RevivedSeat
import com.saturne.cut.ui.components.battle.effects.TravelFlight
import com.saturne.cut.ui.components.battle.effects.UNDERSTUDY_LAND_MILLIS
import com.saturne.cut.ui.components.battle.effects.UnderstudyUi
import com.saturne.cut.ui.components.battle.effects.seatKey
import com.saturne.cut.ui.components.battle.effects.travelMillis
import com.saturne.cut.ui.screens.battle.CombatFrame
import com.saturne.cut.ui.screens.battle.handFace
import com.saturne.cut.ui.screens.battle.roomsUi

/*
 * Images des effets de salle dans le déroulé d'un tour : Piratage, Reboot, Entracte, Cinéma Ambulant, Doublure et Remake.
 * Fonctions pures, appelées par [CombatSequenceBuilder].
 */
/**
 * Piratage : la main sans la carte prise, avec la carte volée à la fin (la pioche du tour arrive ensuite), et les deux
 * cartes que l'animation fait changer de camp.
 */
internal fun piracyFrame(
    held: BattleState, state: BattleState, events: List<BattleEvent>, rooms: List<RoomUi>, roomIndex: Int, energy: Int,
): CombatFrame {
    val stolen = events.filterIsInstance<CardStolen>()
    fun card(from: Side) = stolen.firstOrNull { it.from == from }
        ?.let { e -> held.player(from).hand.first { it.instanceId == e.instanceId } }
    val lost = card(Side.A)
    val gained = card(Side.B)
    val hand = held.playerA.hand.filter { it.instanceId != lost?.instanceId } + listOfNotNull(gained)
    return CombatFrame(
        rooms, PIRACY_MILLIS + 300L, focusRoom = roomIndex, hand = hand.map(::handFace), roomEffect = true, energy = energy,
        piracy = PiracyUi(lost?.let(::handFace), gained?.let(::handFace)),
    )
}

/**
 * Reboot : d'abord la main d'avant repart dans la pioche, carte par carte, puis la nouvelle main (pioche du tour comprise)
 * arrive comme une pioche. Rien à montrer si votre main était vide.
 */
internal fun rebootFrames(held: BattleState, state: BattleState, rooms: List<RoomUi>, roomIndex: Int, energy: Int): List<CombatFrame> {
    val old = held.playerA.hand.map(::handFace)
    if (old.isEmpty()) return emptyList()
    val new = state.playerA.hand.map(::handFace)
    return listOf(
        CombatFrame(
            rooms, RETURN_BASE_MILLIS + RETURN_PER_CARD_MILLIS * old.size, focusRoom = roomIndex, hand = old,
            returning = old.mapTo(HashSet()) { it.id }, roomEffect = true, energy = energy,
        ),
        CombatFrame(
            rooms, DRAW_BASE_MILLIS + DRAW_PER_CARD_MILLIS * new.size, focusRoom = roomIndex, hand = new,
            drawn = new.mapTo(HashSet()) { it.id }, roomEffect = true, energy = energy,
        ),
    )
}

/**
 * Entracte : la salle garde ses cartes d'avant jusqu'à ce que le rideau soit fermé, ses totaux compris (The Room retirée
 * change les stats). [before] et [after] : le plateau de part et d'autre du retrait.
 */
internal fun behindCurtain(before: List<RoomUi>, after: List<RoomUi>, roomIndex: Int): List<RoomUi> = after.map { room ->
    if (room.index != roomIndex) return@map room
    val old = before.first { it.index == roomIndex }
    room.copy(
        intermission = IntermissionUi(theirSlotsBefore = old.theirSlots, mySlotsBefore = old.mySlots),
        totalsBefore = RoomTotalsBefore(old.myPv, old.myAtk, old.theirPv, old.theirAtk, delayMillis = INTERMISSION_SWAP_MILLIS),
    )
}

internal fun travelFrame(before: BattleState, arrived: BattleState, travels: List<CardMoved>, config: BattleConfig): CombatFrame {
    fun seatIndex(state: BattleState, room: Int, e: CardMoved) = state.rooms[room].seats(e.side).indexOfFirst { it.card.instanceId == e.instanceId }
    val rooms = roomsUi(arrived, config)
    val flying = travels.mapTo(HashSet()) { it.instanceId.toString() }
    val flights = travels.mapNotNull { e ->
        val room = rooms.first { it.index == e.toRoom }
        val mine = e.side == Side.A
        val face = (if (mine) room.mySlots else room.theirSlots).firstOrNull { it?.id == e.instanceId.toString() } ?: return@mapNotNull null
        TravelFlight(
            face, from = seatKey(e.fromRoom, mine, seatIndex(before, e.fromRoom, e)),
            to = seatKey(e.toRoom, mine, seatIndex(arrived, e.toRoom, e)),
        )
    }
    fun hide(slots: List<CardFaceUi?>) = slots.map { if (it != null && it.id in flying) it.copy(inFlight = true) else it }
    return CombatFrame(
        rooms.map { it.copy(mySlots = hide(it.mySlots), theirSlots = hide(it.theirSlots)) },
        travelMillis(flights.size), flights = flights,
    )
}

/** Doublure : pour chaque carte flop retirée par une pose, son identifiant et celui de la carte qui prend sa place. */
internal fun replacementsOf(resolution: List<BattleEvent>): Map<String, String> {
    val replacements = LinkedHashMap<String, String>()
    var removed: CardRemoved? = null
    for (e in resolution) when {
        e is CardRemoved -> removed = e
        e is CardPlaced && removed?.roomIndex == e.roomIndex && removed.side == e.side -> {
            replacements[removed.instanceId.toString()] = e.instanceId.toString()
            removed = null
        }
    }
    return replacements
}

/** Doublure : chaque salle garde la face d'avant des cartes remplacées, que l'animation arrache sous la nouvelle. */
internal fun tearingOff(before: List<RoomUi>, after: List<RoomUi>, replacements: Map<String, String>): List<RoomUi> = after.map { room ->
    val old = before.first { it.index == room.index }
    fun seats(slots: List<CardFaceUi?>, mine: Boolean) = slots.mapNotNull { face ->
        val arriving = face?.let { replacements[it.id] } ?: return@mapNotNull null
        ReplacedSeat(mine, arriving, face)
    }
    val replaced = seats(old.mySlots, mine = true) + seats(old.theirSlots, mine = false)
    if (replaced.isEmpty()) room else room.copy(
        understudy = UnderstudyUi(replaced),
        totalsBefore = RoomTotalsBefore(old.myPv, old.myAtk, old.theirPv, old.theirAtk, delayMillis = UNDERSTUDY_LAND_MILLIS),
    )
}

/** Remake : les cartes [revived] restent flop à l'écran jusqu'au claquement du clap, les totaux de la salle aussi. */
internal fun underClap(before: List<RoomUi>, after: List<RoomUi>, roomIndex: Int, revived: Set<String>): List<RoomUi> = after.map { room ->
    if (room.index != roomIndex) return@map room
    val old = before.first { it.index == roomIndex }
    fun seats(slots: List<CardFaceUi?>, mine: Boolean) =
        slots.mapIndexedNotNull { i, card -> card?.takeIf { it.id in revived }?.let { RevivedSeat(mine, i, it) } }
    room.copy(
        remake = RemakeUi(seats(old.mySlots, mine = true) + seats(old.theirSlots, mine = false)),
        totalsBefore = RoomTotalsBefore(old.myPv, old.myAtk, old.theirPv, old.theirAtk, delayMillis = REMAKE_SWAP_MILLIS),
    )
}
