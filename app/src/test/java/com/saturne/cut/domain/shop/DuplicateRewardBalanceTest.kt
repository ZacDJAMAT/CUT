package com.saturne.cut.domain.shop

import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackRules
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.wallet.DuplicateReward
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Collection complète : chaque carte tirée est un doublon. Les billets rendus en moyenne par un pack doivent rester sous
 * son prix, sinon racheter des packs ferait gagner des billets à l'infini.
 */
class DuplicateRewardBalanceTest {
    private val full: Map<CardRarity, List<Int>> = CardRarity.entries.associateWith { listOf(it.ordinal) }
    private val pools: Map<PackFamily, Map<CardRarity, List<Int>>> = mapOf(
        PackFamily.MOVIES to full,
        PackFamily.SERIES to full,
        PackFamily.PEOPLE to full + (CardRarity.MYTHIC to emptyList()),
    )

    /** Espérance exacte des billets d'un tirage de 5 cartes dans [chances], garantie comprise (5^5 combinaisons). */
    private fun expectedBillets(chances: Map<CardRarity, Float>, guaranteed: CardRarity): Double {
        val rarities = chances.keys.toList()
        var expected = 0.0
        fun visit(drawn: List<CardRarity>, probability: Double) {
            if (probability == 0.0) return
            if (drawn.size == BoosterGachaEngine.CARDS_PER_PACK) {
                // Comme le moteur : triées, la dernière (la meilleure) remplacée si aucune n'atteint la garantie
                val sorted = drawn.sortedBy { it.ordinal }
                val final = if (sorted.none { it >= guaranteed }) sorted.dropLast(1) + guaranteed else sorted
                expected += probability * final.sumOf { DuplicateReward.billets(it) }
                return
            }
            rarities.forEach { visit(drawn + it, probability * chances.getValue(it) / PERCENT) }
        }
        visit(emptyList(), 1.0)
        return expected
    }

    private fun expectedPackBillets(rules: PackRules): Double {
        val god = BoosterGachaEngine.GOD_PACK_CHANCE.toDouble()
        return god * expectedBillets(rules.godTable.chancesPercent(), rules.guaranteed) +
            (1 - god) * expectedBillets(rules.cardTable.chancesPercent(), rules.guaranteed)
    }

    @Test fun `les doublons rapportent moins que le prix de chaque pack`() {
        PackTier.entries.forEach { tier ->
            PackFamily.entries.forEach { family ->
                val expected = expectedPackBillets(PackRules.forPool(tier, pools.getValue(family)))
                val price = ShopCatalog.price(tier, family).amount
                assertTrue("$tier $family : $expected billets attendus pour $price", expected < price)
            }
        }
    }

    @Test fun `calcul de reference du pack standard`() {
        // Sans garantie ni god pack, une carte Standard vaut 81,125 billets : la garantie et le god pack l'augmentent
        val rules = PackRules.forPool(PackTier.STANDARD, full)
        val plain = expectedBillets(rules.cardTable.chancesPercent(), CardRarity.COMMON)
        assertEquals(5 * 81.125, plain, 1e-3)
        assertTrue(expectedPackBillets(rules) > plain)
    }

    @Test fun `prix valides`() {
        val expected = mapOf(
            PackFamily.MOVIES to listOf(500, 1_200, 2_500, 5_000),
            PackFamily.SERIES to listOf(500, 1_200, 2_500, 5_000),
            PackFamily.PEOPLE to listOf(450, 1_000, 2_000, 4_000),
        )
        expected.forEach { (family, prices) ->
            assertEquals(prices, PackTier.entries.map { ShopCatalog.price(it, family).amount })
        }
    }

    private companion object {
        const val PERCENT = 100.0
    }
}
