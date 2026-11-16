package com.saturne.cut.domain.battle.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CineClap/03-stats/calcul-stats.md sections 1, 3 et 5, avec le réglage « variante prudente » figé sur ordre de
 * l'utilisateur (échelle K = 15 au lieu de 10, efficacité 1,2 au lieu de 0,6 [VALIDÉ], part d'ATK plafonnée à 0,65, coût 5 x0,85, coût 1 x1,3, bonus des acteurs x1,5).
 * Les valeurs attendues sont les tables de la bible recalculées à la main avec ce réglage (milieu de bande).
 */
class CardStatsFormulaTest {
    private val c = FormulaConfig()

    @Test fun defaultConfigIsTheCautiousVariant() {
        assertEquals(1.2, c.efficiency, 0.0)
        assertEquals(15.0, c.statScale, 0.0)
        assertEquals(0.65, c.shareMax, 0.0)
        assertEquals(1.3, c.costValueScale[1], 0.0)
        assertEquals(0.85, c.costValueScale[5], 0.0)
        assertEquals(1.5, c.actorMultiplier, 0.0)
    }

    @Test fun costBandsFollowNotorietyThresholds() {
        assertEquals(1, CardStatsFormula.costOf(10.0, c))
        assertEquals(2, CardStatsFormula.costOf(28.75, c))
        assertEquals(3, CardStatsFormula.costOf(80.0, c))
        assertEquals(4, CardStatsFormula.costOf(95.0, c))
        assertEquals(5, CardStatsFormula.costOf(99.5, c))
        assertEquals(5, CardStatsFormula.costOf(100.0, c))
    }

    @Test fun midBandStatsMatchAdjustedTable() {
        val tank = listOf(1 to 16, 1 to 24, 2 to 36, 3 to 48, 5 to 51)
        val balanced = listOf(2 to 10, 3 to 15, 5 to 23, 8 to 30, 13 to 32)
        val glass = listOf(3 to 7, 4 to 11, 6 to 16, 11 to 21, 17 to 22)
        for (cost in 1..5) {
            assertEquals(tank[cost - 1], CardStatsFormula.filmStats(cost, 0.5, 0.2, c).let { it.atk to it.pv })
            assertEquals(balanced[cost - 1], CardStatsFormula.filmStats(cost, 0.5, 0.5, c).let { it.atk to it.pv })
            assertEquals(glass[cost - 1], CardStatsFormula.filmStats(cost, 0.5, 0.65, c).let { it.atk to it.pv })
        }
    }

    @Test fun personBonusAtMidBand() {
        assertEquals(listOf(2, 5, 5, 7, 9), (1..5).map { CardStatsFormula.actorBonus(it, 0.5, c) })
        assertEquals(listOf(3, 5, 6, 9, 12), (1..5).map { CardStatsFormula.directorBonus(it, 0.5, c) })
    }

    @Test fun valueVariesByFifteenPercent() {
        assertEquals(16.575, CardStatsFormula.value(1, 0.0, c), 1e-9)
        assertEquals(22.425, CardStatsFormula.value(1, 1.0, c), 1e-9)
    }

    @Test fun shareIsClampedAndProfilesSplitAtFortyAndSixty() {
        assertEquals(0.65, CardStatsFormula.shareOf(1.0, 0.0, c), 1e-9)
        assertEquals(0.2, CardStatsFormula.shareOf(0.0, 1.0, c), 1e-9)
        assertEquals(StatShape.TANK, CardStatsFormula.shapeOf(0.3))
        assertEquals(StatShape.BALANCED, CardStatsFormula.shapeOf(0.5))
        assertEquals(StatShape.GLASS_CANNON, CardStatsFormula.shapeOf(0.7))
    }

    @Test fun percentilesAverageTies() {
        val p = CardStatsFormula.percentiles(doubleArrayOf(5.0, 1.0, 5.0, 9.0))
        assertEquals(listOf(0.5, 0.0, 0.5, 1.0), p.toList().map { Math.round(it * 100) / 100.0 })
        assertTrue(CardStatsFormula.percentiles(doubleArrayOf(3.0)).single() == 0.5)
    }

    @Test fun poolComputesFilmAndPersonStatsFromRows() {
        val rows = listOf(
            CardSourceRow(1, 0, 1, 14.375, 6.0, 1000.0),
            CardSourceRow(2, 0, 1, 14.375, 6.0, 1000.0),
            CardSourceRow(3, 2, 1, 14.375, 0.0, 0.0),
        )
        val out = CardStatsPool.compute(rows, c)
        // Milieu de bande 1 (notoriété 14,375), part d'ATK 0,5 (deux films identiques).
        assertEquals(1, out.getValue(1).cost)
        assertEquals(2 to 10, out.getValue(1).let { it.atk to it.pv })
        assertEquals(2, out.getValue(3).actorBonus)
        assertEquals(3, out.getValue(3).directorBonus)
        assertEquals(0, out.getValue(3).atk)
    }
}
