package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.card
import com.saturne.cut.domain.battle.Kit.director
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.battle.model.TurnPhase
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/salles.md : salles qui piochent, donnent de l'énergie, blessent, créent un jeton ou déplacent. */
class RoomEffectsLot2Test {
    private val deck = (1..4).map { card(it, film("D$it", 1, 1)) }
    private val deckB = (21..24).map { card(it, film("E$it", 1, 1)) }

    /** État prêt à ouvrir le tour [turn] + 1. */
    private fun idle(turn: Int, rooms: List<RoomState>) = Kit.state(turn, rooms, deckA = deck, deckB = deckB).copy(phase = TurnPhase.IDLE)

    private fun begin(state: BattleState, sink: ListSink = ListSink()) = BattleEngine.beginTurn(state, Kit.config, sink)

    private inline fun <reified T : BattleEvent> ListSink.of() = events.filterIsInstance<T>()

    // --- Vidéothèque ---

    @Test fun videoStore_bothDrawOneMoreAtReveal_onlyOnce() {
        val s = begin(idle(1, listOf(room(1, effect = RoomEffect.VIDEO_STORE, revealed = false))))
        assertEquals(2, s.playerA.hand.size)
        assertEquals(2, s.playerB.hand.size)
        val next = begin(Kit.resolve(s))
        assertEquals(3, next.playerA.hand.size)
    }

    // --- Salle de Montage ---

    @Test fun editingRoom_firstPlacementOfTheTurnDrawsOnce() {
        val hand = listOf(card(10, film("A", 1, 5)), card(11, film("B", 1, 5)))
        val s = Kit.state(2, listOf(room(0, effect = RoomEffect.EDITING_ROOM)), handA = hand, deckA = deck, deckB = deckB)
        val r = Kit.resolve(s, planA = Kit.plan(10 to 0, 11 to 0))
        assertEquals(listOf(1), r.playerA.hand.map { it.instanceId })
        assertTrue(r.playerB.hand.isEmpty())
    }

    @Test fun editingRoom_hiddenRoomDrawsNothing() {
        val s = Kit.state(2, listOf(room(0, effect = RoomEffect.EDITING_ROOM, revealed = false)), handA = listOf(card(10, film("A", 1, 5))), deckA = deck)
        assertTrue(Kit.resolve(s, planA = Kit.plan(10 to 0)).playerA.hand.isEmpty())
    }

    // --- Rappel ---

    @Test fun recall_oneDrawPerCardThatFlops() {
        val s = Kit.state(
            3,
            listOf(room(0, a = listOf(seat(0, film("K", 20, 90))), b = listOf(seat(12, film("X", 0, 5)), seat(13, film("Y", 0, 5))), effect = RoomEffect.RECALL)),
            deckA = deck, deckB = deckB,
        )
        val r = Kit.resolve(s)
        assertTrue(r.playerA.hand.isEmpty())
        assertEquals(2, r.playerB.hand.size)
    }

    @Test fun recall_anOldFlopDrawsNothing() {
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 1, 5), flopped = true)), effect = RoomEffect.RECALL)), deckA = deck)
        assertTrue(Kit.resolve(s).playerA.hand.isEmpty())
    }

    // --- Salle Noire ---

    @Test fun darkRoom_wholeAtkHitsTheToughest_surplusLost() {
        val sink = ListSink()
        val s = Kit.state(
            3,
            listOf(room(0, a = listOf(seat(0, film("K", 30, 90))), b = listOf(seat(12, film("X", 0, 10)), seat(13, film("Y", 0, 20))), effect = RoomEffect.DARK_ROOM)),
        )
        val r = Kit.resolve(s, sink = sink)
        assertEquals(listOf(0, 20), r.rooms[0].seatsB.map { it.damage })
        assertEquals(10, sink.of<DamageDealt>().single().lost)
    }

    @Test fun darkRoom_tieGoesToTheLowestSeat() {
        val s = Kit.state(
            3,
            listOf(room(0, a = listOf(seat(0, film("K", 6, 90))), b = listOf(seat(12, film("X", 0, 10)), seat(13, film("Y", 0, 10))), effect = RoomEffect.DARK_ROOM)),
        )
        assertEquals(listOf(6, 0), Kit.resolve(s).rooms[0].seatsB.map { it.damage })
    }

    // --- Carré VIP et Bar à Popcorn ---

    private fun energyRoom(effect: RoomEffect, pvA: Int, pvB: Int) =
        begin(idle(2, listOf(room(0, a = listOf(seat(0, film("A", 0, pvA))), b = listOf(seat(12, film("B", 0, pvB))), effect = effect))))

    @Test fun vip_theLeaderGainsOneEnergy() {
        val s = energyRoom(RoomEffect.VIP, 10, 5)
        assertEquals(4, s.playerA.energy)
        assertEquals(3, s.playerB.energy)
    }

    @Test fun popcornBar_theTrailingCampGainsOneEnergy() {
        val s = energyRoom(RoomEffect.POPCORN_BAR, 10, 5)
        assertEquals(3, s.playerA.energy)
        assertEquals(4, s.playerB.energy)
    }

    @Test fun popcornBar_aCampAtZeroPvGivesNothing() {
        for ((pvA, pvB) in listOf(10 to 0, 0 to 10)) {
            val s = energyRoom(RoomEffect.POPCORN_BAR, pvA, pvB)
            assertEquals(3, s.playerA.energy)
            assertEquals(3, s.playerB.energy)
        }
    }

    @Test fun vipAndPopcorn_tieGivesNothing() {
        for (effect in listOf(RoomEffect.VIP, RoomEffect.POPCORN_BAR)) {
            val s = energyRoom(effect, 7, 7)
            assertEquals(3, s.playerA.energy)
            assertEquals(3, s.playerB.energy)
        }
    }

    // --- Critique Assassine ---

    private fun critic(turn: Int, a: List<SeatedCard>, b: List<SeatedCard> = emptyList()) =
        Kit.state(turn, listOf(room(0, a = a, b = b, effect = RoomEffect.CRITIC)))

    @Test fun critic_lastTurn_toughestOfEachCampLosesHalfRoundedUp() {
        val r = Kit.resolve(critic(6, listOf(seat(0, film("A", 0, 9)), seat(1, film("B", 0, 15))), listOf(seat(12, film("C", 0, 20)))))
        assertEquals(listOf(0, 8), r.rooms[0].seatsA.map { it.damage })
        assertEquals(10, r.rooms[0].seatsB[0].damage)
    }

    @Test fun critic_usesRemainingPv_andSparesPersons() {
        val r = Kit.resolve(critic(6, listOf(seat(0, film("A", 0, 30), damage = 25), seat(1, film("B", 0, 11)), seat(2, director("R", 2)))))
        assertEquals(listOf(25, 8, 0), r.rooms[0].seatsA.map { it.damage })
    }

    @Test fun critic_earlierTurnsDoNothing() {
        assertEquals(0, Kit.resolve(critic(5, listOf(seat(0, film("A", 0, 20))))).rooms[0].seatsA[0].damage)
    }

    @Test fun critic_lastPvFlops() {
        val sink = ListSink()
        val r = Kit.resolve(critic(6, listOf(seat(0, film("A", 0, 10), damage = 9))), sink = sink)
        assertTrue(r.rooms[0].seatsA[0].flopped)
        assertEquals(1, sink.of<CardFlopped>().size)
    }

    // --- Salle des Bides ---

    @Test fun flopRoom_oneNavetPerCampInEachOtherRoom() {
        val s = begin(idle(0, listOf(room(0, effect = RoomEffect.FLOP_ROOM, revealed = false))))
        assertTrue(s.rooms[0].seatsA.isEmpty())
        for (i in 1..2) for (side in Side.entries) {
            val navet = s.rooms[i].seats(side).single()
            assertTrue(navet.flopped)
            assertSame(TokenDefs.NAVET, navet.card.def)
        }
        assertEquals(4, s.rooms.flatMap { it.seatsA + it.seatsB }.map { it.card.instanceId }.toSet().size)
    }

    @Test fun flopRoom_fullCampGetsNoNavet() {
        val full = (0..3).map { seat(it, film("F$it", 0, 5)) }
        val s = begin(idle(0, listOf(room(0, effect = RoomEffect.FLOP_ROOM, revealed = false), room(1, a = full))))
        assertEquals(4, s.rooms[1].seatsA.size)
        assertEquals(1, s.rooms[1].seatsB.size)
    }

    @Test fun flopRoom_navetInRecallRoomDraws() {
        val s = begin(idle(1, listOf(room(0, effect = RoomEffect.RECALL), room(1, effect = RoomEffect.FLOP_ROOM, revealed = false))))
        // Pioche du tour, plus celle du Rappel
        assertEquals(2, s.playerA.hand.size)
        assertEquals(2, s.playerB.hand.size)
    }

    // --- Convention ---

    @Test fun convention_personsOfOtherRoomsMoveHere_inRoomThenSeatOrder_whileSeatsAreFree() {
        val here = listOf(seat(0, film("A", 0, 5)), seat(1, film("B", 0, 5)))
        val first = listOf(seat(2, actor("P1", 1)), seat(3, film("C", 0, 5)))
        val third = listOf(seat(4, director("P2", 1)), seat(5, actor("P3", 1)))
        val sink = ListSink()
        val s = begin(
            idle(5, listOf(room(0, a = first), room(1, a = here, effect = RoomEffect.CONVENTION), room(2, a = third))), sink,
        )
        assertEquals(listOf(0, 1, 2, 4), s.rooms[1].seatsA.map { it.card.instanceId })
        assertEquals(listOf(3), s.rooms[0].seatsA.map { it.card.instanceId })
        assertEquals(listOf(5), s.rooms[2].seatsA.map { it.card.instanceId })
        assertEquals(2, sink.of<CardMoved>().size)
        assertEquals(1, sink.of<RoomTriggered>().size)
    }

    @Test fun convention_waitsForTurnSix() {
        val rooms = listOf(room(0, a = listOf(seat(0, actor("P", 1)))), room(1, effect = RoomEffect.CONVENTION))
        assertEquals(1, begin(idle(4, rooms)).rooms[0].seatsA.size)
        assertEquals(1, begin(idle(5, rooms)).rooms[1].seatsA.size)
    }

    @Test fun convention_filmLosingItsDirectorFlopsOnlyAtResolution() {
        val first = listOf(seat(2, director("P", 5)), seat(3, film("C", 0, 5), damage = 6))
        val s = begin(idle(5, listOf(room(0, a = first), room(1, effect = RoomEffect.CONVENTION))))
        assertFalse(s.rooms[0].seatsA.single().flopped)
        assertTrue(Kit.resolve(s).rooms[0].seatsA.single().flopped)
    }
}
