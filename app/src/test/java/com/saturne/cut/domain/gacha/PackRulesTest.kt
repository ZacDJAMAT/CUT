package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CardRarity.COMMON
import com.saturne.cut.domain.model.CardRarity.EPIC
import com.saturne.cut.domain.model.CardRarity.LEGENDARY
import com.saturne.cut.domain.model.CardRarity.MYTHIC
import com.saturne.cut.domain.model.CardRarity.RARE
import org.junit.Assert.assertEquals
import org.junit.Test

class PackRulesTest {
    private val epsilon = 1e-4f
    private val full: Map<CardRarity, List<Int>> = CardRarity.entries.associateWith { listOf(it.ordinal) }

    /** Pool des Personnages : aucune Mythique. */
    private val people = full + (MYTHIC to emptyList())

    private fun assertChances(expected: List<Float>, actual: Map<CardRarity, Float>) {
        // Ordre : Mythique, Légendaire, Épique, Rare, Commune
        assertEquals(listOf(MYTHIC, LEGENDARY, EPIC, RARE, COMMON), actual.keys.toList())
        expected.zip(actual.values).forEachIndexed { i, (e, a) -> assertEquals("rang $i", e, a, epsilon) }
    }

    @Test fun `les quatre tables sont celles decidees et totalisent 100`() {
        val expected = mapOf(
            PackTier.STANDARD to listOf(0.1f, 0.9f, 7.75f, 21.25f, 70f),
            PackTier.GOLD to listOf(0.25f, 2.25f, 15f, 32.5f, 50f),
            PackTier.DIAMOND to listOf(0.5f, 4.5f, 25f, 40f, 30f),
            PackTier.RUBY to listOf(1f, 9f, 35f, 40f, 15f),
        )
        expected.forEach { (tier, chances) ->
            val table = PackRules.forPool(tier, full).cardTable.chancesPercent()
            assertChances(chances, table)
            assertEquals(tier.name, 100f, table.values.sum(), epsilon)
        }
    }

    @Test fun `garanties par niveau`() {
        assertEquals(RARE, PackRules.forPool(PackTier.STANDARD, full).guaranteed)
        assertEquals(EPIC, PackRules.forPool(PackTier.GOLD, full).guaranteed)
        assertEquals(EPIC, PackRules.forPool(PackTier.DIAMOND, full).guaranteed)
        assertEquals(LEGENDARY, PackRules.forPool(PackTier.RUBY, full).guaranteed)
    }

    @Test fun `god pack identique pour tous les niveaux`() {
        PackTier.entries.forEach { tier ->
            assertChances(listOf(6f, 34f, 60f, 0f, 0f), PackRules.forPool(tier, full).godTable.chancesPercent())
        }
    }

    @Test fun `personnages sans mythique la part passe a la legendaire`() {
        val expected = mapOf(
            PackTier.STANDARD to listOf(0f, 1f, 7.75f, 21.25f, 70f),
            PackTier.GOLD to listOf(0f, 2.5f, 15f, 32.5f, 50f),
            PackTier.DIAMOND to listOf(0f, 5f, 25f, 40f, 30f),
            PackTier.RUBY to listOf(0f, 10f, 35f, 40f, 15f),
        )
        expected.forEach { (tier, chances) ->
            val rules = PackRules.forPool(tier, people)
            assertChances(chances, rules.cardTable.chancesPercent())
            assertChances(listOf(0f, 40f, 60f, 0f, 0f), rules.godTable.chancesPercent())
        }
    }

    @Test fun `garantie descendue a la rarete presente la plus proche`() {
        val noLegendaryOrMythic = full + (LEGENDARY to emptyList()) + (MYTHIC to emptyList())
        assertEquals(EPIC, PackRules.forPool(PackTier.RUBY, noLegendaryOrMythic).guaranteed)
        val noEpic = full + (EPIC to emptyList())
        assertEquals(RARE, PackRules.forPool(PackTier.GOLD, noEpic).guaranteed)
        // God pack sans Épique : sa part (fallback) descend à la Rare
        assertChances(listOf(6f, 34f, 0f, 60f, 0f), PackRules.forPool(PackTier.GOLD, noEpic).godTable.chancesPercent())
        assertChances(listOf(0.25f, 2.25f, 0f, 47.5f, 50f), PackRules.forPool(PackTier.GOLD, noEpic).cardTable.chancesPercent())
    }

    @Test fun `rarete absente de la map traitee comme vide`() {
        val rules = PackRules.forPool(PackTier.STANDARD, full - MYTHIC)
        assertEquals(0f, rules.cardTable.chancesPercent().getValue(MYTHIC), epsilon)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `pool sans commune refuse`() {
        PackRules.forPool(PackTier.STANDARD, full + (COMMON to emptyList()))
    }
}
