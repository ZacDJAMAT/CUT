package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackOdds
import com.saturne.cut.domain.gacha.PackRules
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.ui.components.boosterStyle
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.PurchaseOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopLabelsTest {

    @Test fun `taux affiches en francais sans zero inutile`() {
        val odds = PackOdds(PackRules.forRarities(PackTier.STANDARD, CardRarity.entries.toSet()))
        val shown = odds.cardChancesPercent().mapValues { formatPercent(it.value) }
        assertEquals(
            mapOf(
                CardRarity.MYTHIC to "0,1", CardRarity.LEGENDARY to "0,9", CardRarity.EPIC to "7,75",
                CardRarity.RARE to "21,25", CardRarity.COMMON to "70",
            ),
            shown,
        )
        assertEquals("1", formatPercent(PackOdds.GOD_PACK_CHANCE_PERCENT))
        assertEquals(listOf("6", "34", "60"), odds.godPackCardChancesPercent().values.map(::formatPercent))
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
        assertNull(PurchaseOutcome.InvalidQuantity.toNotice())
        assertNull(PurchaseOutcome.Bought("pack").toNotice())
    }

    @Test fun `chaque niveau a son sachet et son nom`() {
        assertEquals(PackTier.entries.size, PackTier.entries.map { it.boosterStyle() }.toSet().size)
        assertEquals(PackTier.entries.size, PackTier.entries.map { it.nameRes() }.toSet().size)
        assertEquals(PackFamily.entries.size, PackFamily.entries.map { it.labelRes() }.toSet().size)
    }

    @Test fun `taux affiches par type ceux du tirage dans le pool du type`() {
        val withoutMythic = CardRarity.entries.toSet() - CardRarity.MYTHIC
        PackTier.entries.forEach { tier ->
            val people = PackOdds(PackRules.forRarities(tier, withoutMythic))
            assertEquals(tier.name, 0f, people.cardChancesPercent().getValue(CardRarity.MYTHIC))
            assertEquals(tier.name, 100f, people.cardChancesPercent().values.sum(), 0.001f)
            assertTrue(tier.name, people.cardChancesPercent().getValue(CardRarity.LEGENDARY) > 0f)
            val all = PackOdds(PackRules.forRarities(tier, CardRarity.entries.toSet()))
            assertTrue(tier.name, all.cardChancesPercent().getValue(CardRarity.MYTHIC) > 0f)
        }
    }
}
