package com.saturne.cut.tools.formula

import org.junit.Assert.assertEquals
import org.junit.Test

/** CineClap/03-stats/calcul-stats.md sections 1, 3 et 5 : le calculateur reproduit les tables de la bible. */
class FormulaStatsTest {
    private val p = FormulaParams()

    @Test fun costBandsFollowNotorietyThresholds() {
        assertEquals(1, StatCalculator.costOf(10.0, p))
        assertEquals(2, StatCalculator.costOf(28.75, p))
        assertEquals(3, StatCalculator.costOf(80.0, p))
        assertEquals(4, StatCalculator.costOf(95.0, p))
        assertEquals(5, StatCalculator.costOf(99.5, p))
        assertEquals(5, StatCalculator.costOf(100.0, p))
    }

    @Test fun midBandStatsMatchBibleTable() {
        val tank = listOf(1 to 8, 2 to 16, 3 to 24, 4 to 32, 8 to 40)
        val balanced = listOf(2 to 5, 4 to 10, 6 to 15, 11 to 20, 21 to 25)
        val glass = listOf(3 to 2, 7 to 4, 10 to 6, 18 to 8, 33 to 10)
        for (cost in 1..5) {
            assertEquals(tank[cost - 1], StatCalculator.stats(cost, 0.5, 0.2, p))
            assertEquals(balanced[cost - 1], StatCalculator.stats(cost, 0.5, 0.5, p))
            assertEquals(glass[cost - 1], StatCalculator.stats(cost, 0.5, 0.8, p))
        }
    }

    @Test fun personBonusAtMidBandMatchesTable() {
        assertEquals(listOf(1, 2, 2, 3, 4), (1..5).map { StatCalculator.personBonus(p.actorBonus, it, 0.5, p) })
        assertEquals(listOf(2, 3, 4, 6, 8), (1..5).map { StatCalculator.personBonus(p.directorBonus, it, 0.5, p) })
    }

    @Test fun valueVariesByFifteenPercent() {
        assertEquals(8.5, StatCalculator.value(1, 0.0, p), 1e-9)
        assertEquals(11.5, StatCalculator.value(1, 1.0, p), 1e-9)
    }
}
