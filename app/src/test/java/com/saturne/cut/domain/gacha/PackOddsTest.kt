package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

class PackOddsTest {
    private val epsilon = 1e-4f

    private fun assertChances(expected: Map<CardRarity, Float>, actual: Map<CardRarity, Float>) {
        assertEquals(expected.keys, actual.keys)
        expected.forEach { (rarity, percent) -> assertEquals(rarity.name, percent, actual.getValue(rarity), epsilon) }
    }

    @Test fun `taux d'une carte normale deduits des seuils`() {
        assertChances(
            mapOf(
                CardRarity.MYTHIC to 0.1f, CardRarity.LEGENDARY to 0.9f, CardRarity.EPIC to 7.75f,
                CardRarity.RARE to 21.25f, CardRarity.COMMON to 70f,
            ),
            PackOdds.cardChancesPercent(),
        )
    }

    @Test fun `taux d'une carte de god pack et rarete minimale`() {
        assertChances(
            mapOf(CardRarity.MYTHIC to 6f, CardRarity.LEGENDARY to 34f, CardRarity.EPIC to 60f),
            PackOdds.godPackCardChancesPercent(),
        )
        assertEquals(CardRarity.EPIC, PackOdds.godPackMinRarity)
    }

    @Test fun `chaque table totalise 100 pour cent`() {
        assertEquals(100f, PackOdds.cardChancesPercent().values.sum(), epsilon)
        assertEquals(100f, PackOdds.godPackCardChancesPercent().values.sum(), epsilon)
    }

    @Test fun `garanties et god pack lus dans le moteur`() {
        assertEquals(5, PackOdds.CARDS_PER_PACK)
        assertEquals(CardRarity.RARE, PackOdds.guaranteedRarity)
        assertEquals(1f, PackOdds.GOD_PACK_CHANCE_PERCENT, epsilon)
        assertEquals(149, PackOdds.EPIC_PITY_PACKS)
    }

    @Test fun `les taux affiches sont ceux que le tirage donne reellement`() {
        val random = Random(42)
        val rolls = 400_000
        val counts = List(rolls) { RarityTable.STANDARD.roll(random) }.groupingBy { it }.eachCount()
        PackOdds.cardChancesPercent().forEach { (rarity, percent) ->
            val observed = 100f * (counts[rarity] ?: 0) / rolls
            assertEquals(rarity.name, percent, observed, 0.2f)
        }
    }
}
