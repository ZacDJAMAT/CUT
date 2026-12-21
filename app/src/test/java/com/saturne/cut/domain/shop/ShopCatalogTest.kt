package com.saturne.cut.domain.shop

import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.wallet.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopCatalogTest {

    @Test fun `quatre packs par type dans l'ordre du carrousel`() {
        PackFamily.entries.forEach { family ->
            assertEquals(family.name, PackTier.entries, ShopCatalog.offers(family).map { it.tier })
        }
    }

    @Test fun `prix des films et des series`() {
        listOf(PackFamily.MOVIES, PackFamily.SERIES).forEach { family ->
            assertEquals(listOf(500, 1_200, 2_500, 5_000), ShopCatalog.offers(family).map { it.price.amount })
        }
    }

    @Test fun `prix des personnages plus bas`() {
        assertEquals(listOf(450, 1_000, 2_000, 4_000), ShopCatalog.offers(PackFamily.PEOPLE).map { it.price.amount })
    }

    @Test fun `tous les packs sont en vente en billets et le prix croit avec le niveau`() {
        PackFamily.entries.forEach { family ->
            val prices = ShopCatalog.offers(family).map { it.price }
            assertTrue(prices.all { it.currency == Currency.BILLET })
            assertEquals(prices.sortedBy { it.amount }, prices)
        }
    }

    @Test fun `jusqu'a cinq packs par achat`() {
        assertEquals(5, ShopCatalog.MAX_PACKS_PER_PURCHASE)
    }

    @Test fun `prix de plusieurs packs sans remise`() {
        assertEquals(ShopPrice(Currency.BILLET, 2_500), ShopPrice(Currency.BILLET, 500) * 5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un prix nul est refuse`() {
        ShopPrice(Currency.BILLET, 0)
    }
}
