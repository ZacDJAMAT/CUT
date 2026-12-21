package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.PurchaseOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopUiStateTest {
    private val preview = ShopUiState(sheet = ShopSheet.Preview(PackTier.STANDARD))

    @Test fun `confirmation depuis l'apercu demarre l'achat et efface l'ancien message`() {
        val started = preview.copy(notice = ShopNotice.BuyerChanged).startPurchase()
        assertEquals(preview.copy(purchasing = true), started)
    }

    @Test fun `double confirmation ou ouverture en cours rien ne part`() {
        assertNull(preview.copy(purchasing = true).startPurchase())
        assertNull(preview.copy(opening = true).startPurchase())
        assertNull(ShopUiState().startPurchase())
        assertNull(ShopUiState(sheet = ShopSheet.Rates(PackTier.STANDARD)).startPurchase())
    }

    @Test fun `lot paye l'apercu se ferme et l'ouverture commence`() {
        val after = preview.copy(purchasing = true).afterPurchase(PurchaseOutcome.Bought("pack"))
        assertEquals(ShopUiState(opening = true), after)
    }

    @Test fun `solde insuffisant l'apercu reste ouvert et dit le manque`() {
        val after = preview.copy(purchasing = true).afterPurchase(PurchaseOutcome.InsufficientFunds(300))
        assertFalse(after.purchasing)
        assertFalse(after.opening)
        assertEquals(preview.sheet, after.sheet)
        assertEquals(ShopNotice.InsufficientFunds(300), after.notice)
    }

    @Test fun `echec l'apercu dit si le prix est reste debite`() {
        val after = preview.copy(purchasing = true).afterPurchase(PurchaseOutcome.Failed(IllegalStateException(), charged = false))
        assertEquals(ShopNotice.Failed(charged = false), after.notice)
        assertTrue(after.sheet is ShopSheet.Preview)
    }

    @Test fun `achat deja en cours l'etat ne change que par le premier`() {
        val after = preview.copy(purchasing = true).afterPurchase(PurchaseOutcome.AlreadyBuying)
        assertEquals(preview, after)
    }

    @Test fun `quantite maximale selon le solde, de un a cinq`() {
        assertEquals(1, maxQuantity(balance = 0, unitPrice = 5))
        assertEquals(1, maxQuantity(balance = 4, unitPrice = 5))
        assertEquals(2, maxQuantity(balance = 10, unitPrice = 5))
        assertEquals(5, maxQuantity(balance = 25, unitPrice = 5))
        assertEquals(5, maxQuantity(balance = 1_000, unitPrice = 5))
    }

    @Test fun `quantite choisie bornee a un a cinq et au solde`() {
        // Standard : 5 statuettes
        fun quantityAfter(requested: Int, balance: Int) = (preview.withQuantity(requested, balance).sheet as ShopSheet.Preview).quantity
        assertEquals(3, quantityAfter(3, balance = 100))
        assertEquals(5, quantityAfter(9, balance = 100))
        assertEquals(1, quantityAfter(0, balance = 100))
        assertEquals(1, quantityAfter(-4, balance = 100))
        assertEquals(2, quantityAfter(5, balance = 12))
        assertEquals(1, quantityAfter(4, balance = 4))
    }

    @Test fun `changer la quantite efface l'ancien message`() {
        val after = preview.copy(notice = ShopNotice.InsufficientFunds(10)).withQuantity(2, balance = 100)
        assertNull(after.notice)
    }

    @Test fun `quantite sans effet hors apercu ou pendant le paiement`() {
        val rates = ShopUiState(sheet = ShopSheet.Rates(PackTier.GOLD))
        assertEquals(rates, rates.withQuantity(3, balance = 100))
        val paying = preview.copy(purchasing = true)
        assertEquals(paying, paying.withQuantity(3, balance = 100))
    }

    @Test fun `quatre packs aux prix du catalogue`() {
        assertEquals(PackTier.entries, ShopUiState().offers.map { it.tier })
        assertEquals(5, ShopUiState().offers.first().price.amount)
    }

    @Test fun `regles lues dans les raretes du catalogue, toutes tant qu'elles se chargent`() {
        val withoutMythic = CardRarity.entries.toSet() - CardRarity.MYTHIC
        val state = ShopUiState(rarities = withoutMythic)
        assertEquals(0f, com.saturne.cut.domain.gacha.PackOdds(state.rulesFor(PackTier.RUBY)).cardChancesPercent().getValue(CardRarity.MYTHIC))
        assertTrue(
            com.saturne.cut.domain.gacha.PackOdds(ShopUiState().rulesFor(PackTier.RUBY)).cardChancesPercent().getValue(CardRarity.MYTHIC) > 0f,
        )
    }
}
