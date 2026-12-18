package com.saturne.cut.domain.wallet

import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateRewardTest {
    @Test
    fun `les montants suivent la grille validée`() {
        val expected = mapOf(
            CardRarity.COMMON to 50, CardRarity.RARE to 100, CardRarity.EPIC to 250,
            CardRarity.LEGENDARY to 500, CardRarity.MYTHIC to 1000,
        )
        expected.forEach { (rarity, billets) -> assertEquals(rarity.name, billets, DuplicateReward.billets(rarity)) }
    }

    @Test
    fun `le gain croit avec la rarete`() {
        val gains = CardRarity.entries.sortedBy { it.ordinal }.map(DuplicateReward::billets)
        assertEquals(gains.sorted(), gains)
        assertTrue(gains.distinct().size == gains.size)
    }
}
