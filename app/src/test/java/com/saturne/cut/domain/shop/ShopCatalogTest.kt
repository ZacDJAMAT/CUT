package com.saturne.cut.domain.shop

import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.wallet.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopCatalogTest {

    @Test fun `quatre packs dans l'ordre du carrousel`() {
        assertEquals(PackTier.entries, ShopCatalog.offers().map { it.tier })
    }

    @Test fun `prix en statuettes`() {
        assertEquals(listOf(5, 12, 25, 50), ShopCatalog.offers().map { it.price.amount })
    }

    @Test fun `tous les packs sont en vente en statuettes seulement et le prix croit avec le niveau`() {
        val prices = ShopCatalog.offers().map { it.price }
        assertTrue(prices.all { it.currency == Currency.STATUETTE })
        assertEquals(prices.sortedBy { it.amount }, prices)
    }

    @Test fun `jusqu'a cinq packs par achat`() {
        assertEquals(5, ShopCatalog.MAX_PACKS_PER_PURCHASE)
    }

    @Test fun `prix de plusieurs packs sans remise`() {
        assertEquals(ShopPrice(Currency.STATUETTE, 25), ShopPrice(Currency.STATUETTE, 5) * 5)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un prix nul est refuse`() {
        ShopPrice(Currency.STATUETTE, 0)
    }
}
