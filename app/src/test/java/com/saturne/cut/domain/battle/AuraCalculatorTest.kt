package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.director
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.*
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/regles-combat.md section 5 ; valeurs de CineClap/03-stats/calcul-stats.md section 5. */
class AuraCalculatorTest {
    private val e2 = film("E2", 4, 10, 2)
    private val e1 = film("E1", 2, 5)
    private val t3 = film("T3", 3, 24, 3)
    private val atk = IntArray(4)
    private val pv = IntArray(4)

    private fun aura(seats: List<SeatedCard>, turn: Int, effect: RoomEffect = RoomEffect.NEUTRAL) =
        AuraCalculator.compute(seats, effect, turn, Kit.config, atk, pv)

    @Test fun actorWithoutLink_x1() {
        aura(listOf(seat(0, e2), seat(1, actor("A2", 2, 2))), turn = 3)
        assertEquals(6, atk[0])
    }

    @Test fun actorWithLink_x2() {
        aura(listOf(seat(0, e2), seat(1, actor("A2", 2, 2, setOf("E2")))), turn = 3)
        assertEquals(8, atk[0])
    }

    @Test fun linkPlusLastTurn_x3() {
        aura(listOf(seat(0, e2), seat(1, actor("A2", 2, 2, setOf("E2")))), turn = 6)
        assertEquals(10, atk[0])
    }

    @Test fun lastTurnWithoutLink_x2() {
        aura(listOf(seat(0, e1), seat(1, actor("A2", 2, 2))), turn = 6)
        assertEquals(6, atk[0])
    }

    @Test fun multiplierIsCappedAtThree() {
        aura(listOf(seat(0, e2), seat(1, actor("A2", 2, 2, setOf("E2")))), turn = 6, effect = RoomEffect.OPEN_CASTING)
        assertEquals(4 + 2 * 3, atk[0])
    }

    @Test fun directorGivesPv_r3OnT3() {
        aura(listOf(seat(0, t3), seat(1, director("R3", 4, 3))), turn = 3)
        assertEquals(28, pv[0])
        assertEquals(3, atk[0])
    }

    @Test fun bonusAppliesToWoundedCard_e1MinusFourWithR1() {
        aura(listOf(seat(0, e1, damage = 4), seat(1, director("R1", 2, 1))), turn = 3)
        assertEquals(7, pv[0])
        assertEquals(3, pv[0] - 4)
    }

    @Test fun personsAndFlopsGetNoStats() {
        aura(listOf(seat(0, e1, damage = 5, flopped = true), seat(1, actor("A", 3))), turn = 3)
        assertEquals(0, atk[0]); assertEquals(0, pv[0]); assertEquals(0, atk[1]); assertEquals(0, pv[1])
    }

    @Test fun personPlacedOnLastTurnGetsLastTurnBonus() {
        val sink = ListSink()
        val a2 = actor("A2", 2, 2)
        val s = Kit.state(
            6,
            listOf(room(0, a = listOf(seat(0, e1)))),
            handA = listOf(Kit.card(1, a2)),
        )
        Kit.resolve(s, planA = Kit.plan(1 to 0), sink = sink)
        val a = sink.events.filterIsInstance<AuraComputed>().single { it.instanceId == 0 }
        assertEquals(2 + 2 * 2, a.atk)
    }
}
