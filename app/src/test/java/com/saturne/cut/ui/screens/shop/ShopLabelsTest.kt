package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.gacha.PackOdds
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.PurchaseOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShopLabelsTest {

    @Test fun `taux affiches en francais sans zero inutile`() {
        val shown = PackOdds.cardChancesPercent().mapValues { formatPercent(it.value) }
        assertEquals(
            mapOf(
                CardRarity.MYTHIC to "0,1", CardRarity.LEGENDARY to "0,9", CardRarity.EPIC to "7,75",
                CardRarity.RARE to "21,25", CardRarity.COMMON to "70",
            ),
            shown,
        )
        assertEquals("1", formatPercent(PackOdds.GOD_PACK_CHANCE_PERCENT))
        assertEquals(listOf("6", "34", "60"), PackOdds.godPackCardChancesPercent().values.map(::formatPercent))
    }

    @Test fun `montant groupe par milliers`() {
        assertEquals("1000", formatAmount(1_000).filter(Char::isDigit))
        assertEquals(5, formatAmount(1_000).length)
        assertEquals("950", formatAmount(950))
    }

    @Test fun `issue d'achat vers message de l'apercu`() {
        assertEquals(ShopNotice.InsufficientFunds(200), PurchaseOutcome.InsufficientFunds(200).toNotice())
        assertEquals(ShopNotice.Failed(charged = true), PurchaseOutcome.Failed(IllegalStateException(), charged = true).toNotice())
        assertEquals(ShopNotice.BuyerChanged, PurchaseOutcome.BuyerChanged.toNotice())
        assertNull(PurchaseOutcome.AlreadyBuying.toNotice())
        assertNull(PurchaseOutcome.NotForSale.toNotice())
        assertNull(PurchaseOutcome.Bought("pack").toNotice())
    }
}
