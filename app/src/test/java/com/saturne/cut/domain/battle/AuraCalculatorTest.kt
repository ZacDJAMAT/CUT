package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.director
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.AuraCalculator
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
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

    // Capacités mythiques de palier 1 (CineClap/02-regles/mythiques.md)

    private fun myth(id: String, atk: Int, pv: Int, ability: MythicAbility, rarity: CardRarity = CardRarity.COMMON) =
        FilmDef(id, id, rarity, 1, CardKind.MOVIE, atk, pv, null, null, ability)

    private fun ally(id: String, rarity: CardRarity = CardRarity.COMMON) = film(id, 1, 1, rarity = rarity)

    @Test fun primeTime_onlyOnTurnsFiveAndSix() {
        val s = listOf(seat(0, myth("P", 2, 10, MythicAbility.PRIME_TIME)))
        aura(s, turn = 4); assertEquals(2, atk[0])
        aura(s, turn = 5); assertEquals(2 + 14, atk[0])
        aura(s, turn = 6); assertEquals(2 + 14, atk[0])
    }

    @Test fun performanceCapturee_doublesActorBonusCappedAtThree() {
        val a = actor("A2", 2, 2)
        aura(listOf(seat(0, myth("D", 4, 10, MythicAbility.PERFORMANCE_CAPTUREE)), seat(1, a)), turn = 3)
        assertEquals(4 + 2 * 2, atk[0])
        aura(listOf(seat(0, myth("D", 4, 10, MythicAbility.PERFORMANCE_CAPTUREE)), seat(1, actor("A3", 2, 2, setOf("D")))), turn = 3)
        assertEquals(4 + 2 * 3, atk[0])
    }

    @Test fun sacre_addsOneToDirectorMultiplier() {
        val r = director("R", 3)
        aura(listOf(seat(0, myth("D", 4, 10, MythicAbility.SACRE)), seat(1, r)), turn = 3)
        assertEquals(10 + 3 * 2 + 12, pv[0]) // +12 PV fixes de Démineurs
        aura(listOf(seat(0, film("F", 4, 10)), seat(1, r)), turn = 3)
        assertEquals(10 + 3, pv[0])
    }

    @Test fun deuxActeursUnRole_actorsAlsoGivePv() {
        aura(listOf(seat(0, myth("P", 4, 10, MythicAbility.DEUX_ACTEURS_UN_ROLE)), seat(1, actor("A", 2))), turn = 3)
        assertEquals(10 + 2 + 10, pv[0]); assertEquals(4 + 2 + 8, atk[0]) // +8 ATK et +10 PV fixes
        aura(listOf(seat(0, film("F", 4, 10)), seat(1, actor("A", 2))), turn = 3)
        assertEquals(10, pv[0])
    }

    @Test fun visionDauteur_directorsAlsoGiveAtk() {
        aura(listOf(seat(0, myth("T", 4, 10, MythicAbility.VISION_DAUTEUR)), seat(1, director("R", 2))), turn = 3)
        assertEquals(4 + 2, atk[0])
        aura(listOf(seat(0, film("F", 4, 10)), seat(1, director("R", 2))), turn = 3)
        assertEquals(4, atk[0])
    }

    @Test fun visionDauteur_flopSourceGivesNothing() {
        aura(listOf(seat(0, film("F", 4, 10)), seat(1, director("R", 2)), seat(2, myth("T", 4, 10, MythicAbility.VISION_DAUTEUR), flopped = true)), turn = 3)
        assertEquals(4, atk[0])
    }

    @Test fun saltonSea_plusThreePvAndNoPersonBonus() {
        aura(listOf(seat(0, myth("S", 4, 10, MythicAbility.SANS_TRUCAGE)), seat(1, actor("A", 2)), seat(2, director("R", 2))), turn = 3)
        assertEquals(4, atk[0]); assertEquals(10 + 30, pv[0])
    }

    @Test fun septNains_oneAtkPerOtherAllyCappedAtThree() {
        val big = IntArray(6); val bigPv = IntArray(6)
        val seats = listOf(seat(0, myth("B", 4, 10, MythicAbility.SEPT_NAINS))) + (1..4).map { seat(it, ally("X$it")) }
        AuraCalculator.compute(seats, RoomEffect.NEUTRAL, 3, Kit.config, big, bigPv)
        assertEquals(4 + 6 * 3, big[0])
        aura(listOf(seat(0, myth("B", 4, 10, MythicAbility.SEPT_NAINS)), seat(1, ally("X"))), turn = 3)
        assertEquals(4 + 6, atk[0])
    }

    @Test fun petitBudget_twoAtkPerAllyCommonOrRareOnly() {
        val seats = listOf(
            seat(0, myth("P", 4, 10, MythicAbility.PETIT_BUDGET)),
            seat(1, ally("C", CardRarity.COMMON)),
            seat(2, ally("R", CardRarity.RARE)),
            seat(3, ally("E", CardRarity.EPIC)),
        )
        aura(seats, turn = 3)
        assertEquals(4 + 8 * 2, atk[0])
    }

    @Test fun publicEnDirect_onePvPerOpposingCardCappedAtThree() {
        val opp = listOf(seat(0, film("o1", 1, 1)), seat(1, film("o2", 1, 1)), seat(2, film("o3", 1, 1), flopped = true), seat(3, film("o4", 1, 1)))
        AuraCalculator.compute(listOf(seat(0, myth("L", 4, 10, MythicAbility.PUBLIC_EN_DIRECT))), RoomEffect.NEUTRAL, 3, Kit.config, atk, pv, opponents = opp)
        assertEquals(10 + 7 * 3, pv[0])
        AuraCalculator.compute(listOf(seat(0, myth("L", 4, 10, MythicAbility.PUBLIC_EN_DIRECT))), RoomEffect.NEUTRAL, 3, Kit.config, atk, pv, opponents = opp.take(2))
        assertEquals(10 + 7 * 2, pv[0])
    }

    @Test fun capDuMilliard_threeAtkWhileCampPvAbove20() {
        aura(listOf(seat(0, myth("T", 4, 10, MythicAbility.CAP_DU_MILLIARD)), seat(1, film("F", 2, 15))), turn = 3)
        assertEquals(4 + 20, atk[0])
        aura(listOf(seat(0, myth("T", 4, 10, MythicAbility.CAP_DU_MILLIARD)), seat(1, film("F", 2, 15), damage = 6)), turn = 3)
        assertEquals(4, atk[0])
    }
}
