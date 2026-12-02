package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.card
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.*
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/salles.md : salles qui retirent, ramènent ou remplacent des cartes en cours de partie. */
class RoomEffectsLot4Test {
    private val deck = (1..4).map { card(it, film("D$it", 1, 1)) }
    private val deckB = (21..24).map { card(it, film("E$it", 1, 1)) }

    /** État prêt à ouvrir le tour [turn] + 1. */
    private fun idle(turn: Int, rooms: List<RoomState>) = Kit.state(turn, rooms, deckA = deck, deckB = deckB).copy(phase = TurnPhase.IDLE)

    private fun begin(state: BattleState, sink: ListSink = ListSink()) = BattleEngine.beginTurn(state, Kit.config, sink)

    private fun ids(state: BattleState, room: Int, side: Side) = Kit.seats(state, room, side).map { it.card.instanceId }

    private inline fun <reified T : BattleEvent> ListSink.of() = events.filterIsInstance<T>()

    // --- Entracte (salles.md, Sièges et flops, 9) ---

    @Test fun intermission_removesFlopsOfBothCampsAndTightensSeats() {
        val sink = ListSink()
        val a = listOf(seat(0, film("A", 1, 5)), seat(1, film("B", 1, 5), flopped = true), seat(2, actor("P", 1), flopped = true), seat(3, film("C", 1, 5)))
        val b = listOf(seat(12, TokenDefs.NAVET, flopped = true), seat(13, film("X", 1, 5)))
        val s = begin(idle(2, listOf(room(0, a = a, b = b, effect = RoomEffect.INTERMISSION))), sink)
        assertEquals(listOf(0, 3), ids(s, 0, Side.A))
        assertEquals(listOf(13), ids(s, 0, Side.B))
        assertEquals(listOf(1, 2, 12), sink.of<CardRemoved>().map { it.instanceId })
        assertEquals(RoomEffect.INTERMISSION, sink.of<RoomTriggered>().single().effect)
    }

    @Test fun intermission_alsoActsOnTheTurnItIsRevealed() {
        val s = begin(idle(1, listOf(room(1, a = listOf(seat(0, film("A", 1, 5), flopped = true)), effect = RoomEffect.INTERMISSION, revealed = false))))
        assertTrue(s.rooms[1].seatsA.isEmpty())
    }

    @Test fun intermission_otherRoomsKeepTheirFlops() {
        val flop = listOf(seat(0, film("A", 1, 5), flopped = true))
        val s = begin(idle(2, listOf(room(0, effect = RoomEffect.INTERMISSION), room(1, a = flop))))
        assertEquals(listOf(0), ids(s, 1, Side.A))
    }

    @Test fun intermission_staysQuietWithoutAFlop() {
        val sink = ListSink()
        begin(idle(2, listOf(room(0, a = listOf(seat(0, film("A", 1, 5))), effect = RoomEffect.INTERMISSION))), sink)
        assertTrue(sink.of<RoomTriggered>().isEmpty())
    }

    /** « Flop culte » : la règle vise tous les flops, The Room comprise (décidé le 2026-12-02). */
    @Test fun intermission_alsoRemovesTheRoom() {
        val culte = film("the-room", 1, 5).copy(ability = MythicAbility.FLOP_CULTE)
        val s = begin(idle(2, listOf(room(0, a = listOf(seat(0, culte, flopped = true)), effect = RoomEffect.INTERMISSION))))
        assertTrue(s.rooms[0].seatsA.isEmpty())
    }

    /** Le nettoyage passe avant les effets de révélation : les Navets tiennent un tour (décidé le 2026-12-02). */
    @Test fun intermission_navetsOfALaterRevealStayForOneTurn() {
        val rooms = listOf(room(0, effect = RoomEffect.INTERMISSION), room(1, effect = RoomEffect.FLOP_ROOM, revealed = false))
        val s = begin(idle(1, rooms))
        assertEquals(1, s.rooms[0].seatsA.size)
        val next = begin(Kit.resolve(s))
        assertTrue(next.rooms[0].seatsA.isEmpty())
    }
}
