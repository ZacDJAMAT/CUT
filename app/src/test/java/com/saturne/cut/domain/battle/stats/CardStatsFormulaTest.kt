package com.saturne.cut.domain.battle.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * CineClap/03-stats/calcul-stats.md v0.4 sections 1, 2, 3 et 5 : réglage issu de la simulation d'équilibrage du 2026-11-18
 * (échelle K = 15, efficacité 0,4, variation ±6 %, part d'ATK de 0,2 à 0,65, coût 1 x1,3, coût 5 x0,85, acteurs x2, réalisateurs x1,25).
 * Les valeurs attendues sont les tables de la section 3 et 5 (milieu de bande).
 */
class CardStatsFormulaTest {
    private val c = FormulaConfig()

    @Test fun defaultConfigIsTheSimulatedTuning() {
        assertEquals(0.4, c.efficiency, 0.0)
        assertEquals(0.06, c.variation, 0.0)
        assertEquals(15.0, c.statScale, 0.0)
        assertEquals(0.2, c.shareMin, 0.0)
        assertEquals(0.65, c.shareMax, 0.0)
        assertEquals(1.3, c.costValueScale[1], 0.0)
        assertEquals(0.85, c.costValueScale[5], 0.0)
        assertEquals(2.0, c.actorMultiplier, 0.0)
        assertEquals(1.25, c.directorMultiplier, 0.0)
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
        val tank = listOf(2 to 16, 4 to 24, 6 to 36, 10 to 48, 16 to 51)
        val balanced = listOf(6 to 10, 9 to 15, 14 to 23, 25 to 30, 40 to 32)
        // Coût 4 : 0,65 x 60 / 1,2 vaut 32,4999... en flottant, arrondi à 32.
        val glass = listOf(8 to 7, 12 to 11, 18 to 16, 32 to 21, 52 to 22)
        for (cost in 1..5) {
            assertEquals(tank[cost - 1], CardStatsFormula.filmStats(cost, 0.5, 0.2, c).let { it.atk to it.pv })
            assertEquals(balanced[cost - 1], CardStatsFormula.filmStats(cost, 0.5, 0.5, c).let { it.atk to it.pv })
            assertEquals(glass[cost - 1], CardStatsFormula.filmStats(cost, 0.5, 0.65, c).let { it.atk to it.pv })
        }
    }

    @Test fun personBonusAtMidBand() {
        assertEquals(listOf(3, 6, 6, 9, 12), (1..5).map { CardStatsFormula.actorBonus(it, 0.5, c) })
        assertEquals(listOf(4, 6, 8, 11, 15), (1..5).map { CardStatsFormula.directorBonus(it, 0.5, c) })
    }

    @Test fun valueVariesBySixPercent() {
        assertEquals(18.33, CardStatsFormula.value(1, 0.0, c), 1e-9)
        assertEquals(20.67, CardStatsFormula.value(1, 1.0, c), 1e-9)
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

    /** calcul-stats.md section 6 (décision du 2026-11-18) : coût = coût de l'équivalent non mythique + 1, stats de cet équivalent. */
    @Test fun mythicCostsOneMoreThanItsEquivalentAndKeepsItsStats() {
        val regular = CardSourceRow(1, 0, 1, 14.375, 6.0, 1000.0)
        val mythic = CardSourceRow(2, 0, CardSourceRow.MYTHIC_RARITY_ID, 14.375, 6.0, 1000.0)
        val out = CardStatsPool.compute(listOf(regular, mythic), c)
        assertEquals(1, out.getValue(1).cost)
        assertEquals(2, out.getValue(2).cost)
        assertEquals(6 to 10, out.getValue(2).let { it.atk to it.pv })
        assertEquals(out.getValue(1).position, out.getValue(2).position, 0.0)
    }

    @Test fun mythicCostFollowsNotorietyBandPlusOne() {
        val rows = listOf(10.0, 50.0, 80.0, 95.0, 99.5).mapIndexed { i, n ->
            CardSourceRow(i, 0, CardSourceRow.MYTHIC_RARITY_ID, n, 6.0, 1000.0)
        }
        val out = CardStatsPool.compute(rows, c)
        assertEquals(listOf(2, 3, 4, 5, 6), rows.map { out.getValue(it.dbId).cost })
    }

    @Test fun mythicsDoNotChangeTheStatsOfOtherCards() {
        val regular = listOf(
            CardSourceRow(1, 0, 1, 14.0, 7.0, 5000.0),
            CardSourceRow(2, 0, 1, 15.0, 5.0, 100.0),
            CardSourceRow(3, 0, 1, 16.0, 6.0, 800.0),
        )
        val mythic = CardSourceRow(4, 0, CardSourceRow.MYTHIC_RARITY_ID, 12.0, 8.0, 90000.0)
        val without = CardStatsPool.compute(regular, c)
        val with = CardStatsPool.compute(regular + mythic, c)
        for (r in regular) assertEquals(without.getValue(r.dbId), with.getValue(r.dbId))
    }

    @Test fun mythicIsRankedAmongNonMythicsOfItsEquivalentCost() {
        val regular = (1..9).map { CardSourceRow(it, 0, 1, 14.0, 6.0 + it / 10.0, it * 100.0) }
        // Plus populaire que tous et moins bien noté : plafond d'ATK.
        val mythic = CardSourceRow(10, 0, CardSourceRow.MYTHIC_RARITY_ID, 14.0, 1.0, 1_000_000.0)
        val out = CardStatsPool.compute(regular + mythic, c)
        assertEquals(c.shareMax, out.getValue(10).share, 1e-9)
        assertEquals(0.5, CardStatsFormula.percentileAmong(doubleArrayOf(1.0, 3.0), 2.0), 1e-9)
        assertEquals(0.5, CardStatsFormula.percentileAmong(doubleArrayOf(), 2.0), 1e-9)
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
        assertEquals(6 to 10, out.getValue(1).let { it.atk to it.pv })
        assertEquals(3, out.getValue(3).actorBonus)
        assertEquals(4, out.getValue(3).directorBonus)
        assertEquals(0, out.getValue(3).atk)
    }
}
