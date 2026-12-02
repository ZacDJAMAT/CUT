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

    // --- Remake (salles.md, Sièges et flops, 11) ---

    private fun flop(instanceId: Int, id: String, pv: Int, turn: Int) =
        seat(instanceId, film(id, 1, pv), damage = pv, flopped = true).copy(floppedTurn = turn)

    @Test fun remake_oldestFlopOfEachCampReturnsWithHalfItsBasePvRoundedUp() {
        val sink = ListSink()
        val a = listOf(flop(0, "A", 8, turn = 4), flop(1, "B", 7, turn = 3))
        val b = listOf(flop(12, "X", 10, turn = 4))
        val s = begin(idle(4, listOf(room(0, a = a, b = b, effect = RoomEffect.REMAKE))), sink)
        assertEquals(listOf(true, false), s.rooms[0].seatsA.map { it.flopped })
        assertEquals(3, s.rooms[0].seatsA[1].damage)
        assertEquals(5, s.rooms[0].seatsB[0].damage)
        assertEquals(listOf(1, 12), sink.of<CardRevived>().map { it.instanceId })
    }

    @Test fun remake_sameTurn_lowestSeatReturns() {
        val s = begin(idle(4, listOf(room(0, a = listOf(flop(0, "A", 6, 3), flop(1, "B", 6, 3)), effect = RoomEffect.REMAKE))))
        assertEquals(listOf(false, true), s.rooms[0].seatsA.map { it.flopped })
    }

    @Test fun remake_ignoresNavets() {
        val navet = seat(0, TokenDefs.NAVET, flopped = true).copy(floppedTurn = 1)
        val s = begin(idle(4, listOf(room(0, a = listOf(navet, flop(1, "A", 6, 3)), effect = RoomEffect.REMAKE))))
        assertEquals(listOf(true, false), s.rooms[0].seatsA.map { it.flopped })
    }

    @Test fun remake_onlyOnItsTurn() {
        for (turn in listOf(3, 5)) {
            val s = begin(idle(turn, listOf(room(0, a = listOf(flop(0, "A", 6, 2)), effect = RoomEffect.REMAKE))))
            assertTrue(s.rooms[0].seatsA.single().flopped)
        }
    }

    @Test fun flops_areDatedWithTheTurnTheyHappen() {
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("A", 0, 5))), b = listOf(seat(12, film("X", 9, 90))))))
        assertEquals(3, Kit.resolve(s).rooms[0].seatsA.single().floppedTurn)
    }
}
