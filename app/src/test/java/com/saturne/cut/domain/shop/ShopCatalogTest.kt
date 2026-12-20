package com.saturne.cut.domain.shop

import com.saturne.cut.domain.wallet.Currency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopCatalogTest {

    @Test fun `quatre packs dans l'ordre du carrousel`() {
        assertEquals(
            listOf(ShopPackId.STANDARD, ShopPackId.GOLD, ShopPackId.DIAMOND, ShopPackId.RUBY),
            ShopCatalog.offers.map { it.id },
        )
    }

    @Test fun `le pack Standard coute 1000 billets`() {
        val standard = ShopCatalog.offer(ShopPackId.STANDARD)
        assertTrue(standard.forSale)
        assertEquals(ShopPrice(Currency.BILLET, 1_000), standard.price)
    }

    @Test fun `Or, Diamant et Rubis ne sont pas en vente et n'ont pas de prix`() {
        listOf(ShopPackId.GOLD, ShopPackId.DIAMOND, ShopPackId.RUBY).forEach { id ->
            val offer = ShopCatalog.offer(id)
            assertFalse(id.name, offer.forSale)
            assertNull(id.name, offer.price)
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun `un prix nul est refuse`() {
        ShopPrice(Currency.BILLET, 0)
    }
}
