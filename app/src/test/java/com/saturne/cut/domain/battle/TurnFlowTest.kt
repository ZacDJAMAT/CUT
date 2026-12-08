package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.NoOpSink
import com.saturne.cut.domain.battle.engine.PlanError
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.catalog.TestDecks
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.DrawSkipReason
import com.saturne.cut.domain.battle.model.DrawSkipped
import com.saturne.cut.domain.battle.model.RoomRevealed
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** CineClap/02-regles/regles-combat.md section 4 : main, énergie, salles, sièges. */
class TurnFlowTest {
    private val cfg = Kit.config
    private fun newGame(c: BattleConfig = cfg, sink: EventSink = NoOpSink) =
        BattleEngine.newGame(TestDecks.PALIER_1, TestDecks.FULL_CURVE, c, Random(1), sink)

    @Test fun handIs3ThenFourAtTurn1() {
        val s0 = newGame()
        assertEquals(3, s0.playerA.hand.size)
        val s1 = BattleEngine.beginTurn(s0, cfg)
        assertEquals(4, s1.playerA.hand.size); assertEquals(4, s1.playerB.hand.size)
        assertEquals(1, s1.turn)
    }

    @Test fun instanceIdsSplitBySide() {
        val s = newGame()
        val ids = (s.playerA.deck + s.playerA.hand).map { it.instanceId }.sorted()
        assertEquals((0..11).toList(), ids)
        assertEquals((12..23).toList(), (s.playerB.deck + s.playerB.hand).map { it.instanceId }.sorted())
    }

    /** CineClap/02-regles/regles-combat.md section 4 : pas de taille maximale de main (2026-12-02). */
    @Test fun hand_hasNoLimit_noCardIsLost() {
        var s = BattleEngine.beginTurn(newGame(), cfg)
        repeat(5) { s = Kit.advance(s) }
        assertEquals(9, s.playerA.hand.size)
        assertEquals(3, s.playerA.deck.size)
    }

    @Test fun emptyDeck_skipsDraw() {
        val sink = ListSink()
        val deck = TestDecks.PALIER_1.take(3)
        val s0 = BattleEngine.newGame(deck, deck, cfg, Random(1))
        assertTrue(s0.playerA.deck.isEmpty())
        BattleEngine.beginTurn(s0, cfg, sink)
        assertTrue(sink.events.any { it == DrawSkipped(Side.A, DrawSkipReason.DECK_EMPTY) })
    }

    @Test fun energyEqualsTurn_notCarriedOver_planOfThreeRefusedAtTurn2() {
        var s = BattleEngine.beginTurn(newGame(), cfg)
        assertEquals(1, s.playerA.energy)
        val three = Kit.card(0, film("T3", 3, 24, 3))
        s = Kit.advance(Kit.state(1, handA = listOf(three)))
        assertEquals(2, s.playerA.energy)
        val r = BattleEngine.resolveTurn(s, Kit.plan(0 to 0), TurnPlan.EMPTY, cfg)
        assertEquals(TurnResolution.Rejected(Side.A, PlanError.NotEnoughEnergy(3, 2)), r)
    }

    @Test fun roomIRevealedAtTurnIBeforePlacement() {
        val sink = ListSink()
        var s = newGame()
        val revealedCounts = ArrayList<Int>()
        for (t in 1..4) {
            s = BattleEngine.beginTurn(s, cfg, sink)
            revealedCounts += s.rooms.count { it.revealed }
            s = Kit.resolve(s)
        }
        assertEquals(listOf(1, 2, 3, 3), revealedCounts)
        val reveals = sink.events.filterIsInstance<RoomRevealed>().map { it.roomIndex }
        assertEquals(listOf(0, 1, 2), reveals)
    }

    @Test fun blindPlacementInHiddenRoomIsAccepted() {
        val s = Kit.state(1, listOf(room(2, revealed = false)), handA = listOf(Kit.card(0, film("T1", 1, 8))))
        val r = BattleEngine.resolveTurn(s, Kit.plan(0 to 2), TurnPlan.EMPTY, cfg)
        assertTrue(r is TurnResolution.Resolved)
        assertEquals(1, (r as TurnResolution.Resolved).state.rooms[2].seatsA.size)
    }

    @Test fun fourSeats_fifthRefused() {
        val hand = (0 until 5).map { Kit.card(it, film("F$it", 1, 5)) }
        val s = Kit.state(6, handA = hand, energyA = 6)
        val ok = BattleEngine.resolveTurn(s, Kit.plan(0 to 0, 1 to 0, 2 to 0, 3 to 0), TurnPlan.EMPTY, cfg)
        assertTrue(ok is TurnResolution.Resolved)
        val ko = BattleEngine.resolveTurn(s, Kit.plan(0 to 0, 1 to 0, 2 to 0, 3 to 0, 4 to 0), TurnPlan.EMPTY, cfg)
        assertEquals(TurnResolution.Rejected(Side.A, PlanError.RoomFull(0)), ko)
    }

    @Test fun seatFollowsPlacementOrder() {
        val sink = ListSink()
        val hand = (0 until 3).map { Kit.card(it, film("F$it", 1, 5)) }
        val s = Kit.state(3, handA = hand, energyA = 3)
        val r = Kit.resolve(s, planA = Kit.plan(2 to 1, 0 to 1, 1 to 1), sink = sink)
        assertEquals(listOf(2, 0, 1), r.rooms[1].seatsA.map { it.card.instanceId })
        val seats = sink.events.filterIsInstance<CardPlaced>().map { it.seat }
        assertEquals(listOf(0, 1, 2), seats)
        assertTrue(r.playerA.hand.isEmpty())
    }

    @Test fun invalidPlans_areRejected() {
        val s = Kit.state(3, handA = listOf(Kit.card(0, film("F", 1, 5))))
        assertEquals(PlanError.CardNotInHand(9), (BattleEngine.resolveTurn(s, Kit.plan(9 to 0), TurnPlan.EMPTY, cfg) as TurnResolution.Rejected).error)
        assertEquals(PlanError.DuplicateCard(0), (BattleEngine.resolveTurn(s, Kit.plan(0 to 0, 0 to 1), TurnPlan.EMPTY, cfg) as TurnResolution.Rejected).error)
        assertEquals(PlanError.InvalidRoom(5), (BattleEngine.resolveTurn(s, Kit.plan(0 to 5), TurnPlan.EMPTY, cfg) as TurnResolution.Rejected).error)
    }

    @Test fun placementsAreSimultaneous_bothSidesPlaceBeforeCombat() {
        val s = Kit.state(3, handA = listOf(Kit.card(0, film("A", 3, 9))), handB = listOf(Kit.card(12, film("B", 3, 9))))
        val r = Kit.resolve(s, Kit.plan(0 to 0), Kit.plan(12 to 0))
        assertEquals(3, r.rooms[0].seatsA[0].damage)
        assertEquals(3, r.rooms[0].seatsB[0].damage)
    }
}
