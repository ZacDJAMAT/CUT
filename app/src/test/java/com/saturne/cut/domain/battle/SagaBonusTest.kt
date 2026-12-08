package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.CaptureResolver
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SagaValues
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * CineClap/02-regles/regles-combat.md section 5, bonus de saga (table x3 et même salle, choisies le 2026-11-18) : par autre film
 * vivant de la même saga dans la même salle et le même camp (2 au maximum), bonus additif d'ATK et de PV selon le coût
 * (3/3, 3/6, 3/9, 6/9, 9/12).
 */
class SagaBonusTest {
    private val atk = IntArray(4)
    private val pv = IntArray(4)

    private fun aura(
        seats: List<SeatedCard>, turn: Int = 3, effect: RoomEffect = RoomEffect.NEUTRAL, cfg: BattleConfig = Kit.config,
    ) = AuraCalculator.compute(seats, effect, turn, cfg, atk, pv)

    private fun saga(id: String, cost: Int, saga: Int? = 1, atk: Int = 5, pv: Int = 20) = film(id, atk, pv, cost, sagaId = saga)

    @Test fun twoFilmsOfTheSameSagaInTheSameRoomEachGetTheBonus() {
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3))))
        assertEquals(5 + 3, atk[0]); assertEquals(20 + 9, pv[0])
        assertEquals(5 + 3, atk[1]); assertEquals(20 + 9, pv[1])
    }

    @Test fun bonusDependsOnTheCostOfTheReceivingCard() {
        val expected = mapOf(1 to (3 to 3), 2 to (3 to 6), 3 to (3 to 9), 4 to (6 to 9), 5 to (9 to 12))
        for ((cost, bonus) in expected) {
            aura(listOf(seat(0, saga("A", cost)), seat(1, saga("B", 1))))
            assertEquals("ATK coût $cost", 5 + bonus.first, atk[0])
            assertEquals("PV coût $cost", 20 + bonus.second, pv[0])
        }
        aura(listOf(seat(0, saga("M", 6)), seat(1, saga("B", 1)))) // mythique à 6 : valeur du coût 5
        assertEquals(5 + 9, atk[0]); assertEquals(20 + 12, pv[0])
    }

    @Test fun noBonusAloneOrWithAnotherSagaOrWithoutSaga() {
        aura(listOf(seat(0, saga("A", 3))))
        assertEquals(5, atk[0]); assertEquals(20, pv[0])
        aura(listOf(seat(0, saga("A", 3, saga = 1)), seat(1, saga("B", 3, saga = 2))))
        assertEquals(5, atk[0]); assertEquals(20, pv[0])
        aura(listOf(seat(0, saga("A", 3, saga = null)), seat(1, saga("B", 3, saga = null))))
        assertEquals(5, atk[0]); assertEquals(20, pv[0])
    }

    @Test fun partnerInAnotherRoomOrOnTheOpposingSideDoesNotCount() {
        val state = Kit.state(
            3,
            listOf(
                room(0, a = listOf(seat(0, saga("A", 3))), b = listOf(seat(12, saga("B", 3)))),
                room(1, a = listOf(seat(1, saga("C", 3)))),
            ),
        )
        val captures = CaptureResolver.capture(state, Kit.config)
        // Salle 0 : 20 contre 20 (aucun bonus entre camps adverses) ; salle 1 : une carte seule, sans bonus.
        assertEquals(listOf(null, Side.A, null), captures.byRoom)
        assertEquals(20 + 20, captures.totalPvA)
        assertEquals(20, captures.totalPvB)
    }

    @Test fun flopPartnerGivesNothing() {
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3), damage = 30, flopped = true)))
        assertEquals(5, atk[0]); assertEquals(20, pv[0])
        assertEquals(0, atk[1]); assertEquals(0, pv[1])
    }

    @Test fun atMostTwoPartnersCount() {
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3)), seat(2, saga("C", 3)), seat(3, saga("D", 3))))
        for (i in 0..3) { assertEquals(5 + 2 * 3, atk[i]); assertEquals(20 + 2 * 9, pv[i]) }
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3)), seat(2, saga("C", 3))))
        assertEquals(5 + 2 * 3, atk[0])
    }

    @Test fun bonusIsAdditiveAndNeverMultipliedByTheLastTurn() {
        val actor = actor("P", 2, 2, setOf("A"))
        // Tour 6 : l'acteur donne 2 x 3 = 6 au film lié et 2 x 2 = 4 à l'autre ; le bonus de saga reste +3 ATK / +9 PV.
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3)), seat(2, actor)), turn = 6)
        assertEquals(5 + 6 + 3, atk[0]); assertEquals(20 + 9, pv[0])
        assertEquals(5 + 4 + 3, atk[1])
    }

    @Test fun silentFilmRoomKeepsTheSagaBonus() {
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3)), seat(2, actor("P", 2, 2))), effect = RoomEffect.SILENT_FILM)
        assertEquals(5 + 3, atk[0]); assertEquals(20 + 9, pv[0])
    }

    @Test fun woundedCardKeepsTheBonusInItsPv() {
        aura(listOf(seat(0, saga("A", 3), damage = 10), seat(1, saga("B", 3))))
        assertEquals(29, pv[0])
    }

    @Test fun zeroMaxPartnersDisablesTheBonus() {
        val off = BattleConfig(sagaValues = SagaValues(maxPartners = 0))
        aura(listOf(seat(0, saga("A", 3)), seat(1, saga("B", 3))), cfg = off)
        assertEquals(5, atk[0]); assertEquals(20, pv[0])
    }
}
