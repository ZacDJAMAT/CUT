package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.gacha.PackFamily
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
        assertEquals(1, maxQuantity(balance = 0, unitPrice = 500))
        assertEquals(1, maxQuantity(balance = 499, unitPrice = 500))
        assertEquals(2, maxQuantity(balance = 1_000, unitPrice = 500))
        assertEquals(5, maxQuantity(balance = 2_500, unitPrice = 500))
        assertEquals(5, maxQuantity(balance = 1_000_000, unitPrice = 500))
    }

    @Test fun `quantite choisie bornee a un a cinq et au solde`() {
        // Films Standard : 500 billets
        fun quantityAfter(requested: Int, balance: Int) = (preview.withQuantity(requested, balance).sheet as ShopSheet.Preview).quantity
        assertEquals(3, quantityAfter(3, balance = 10_000))
        assertEquals(5, quantityAfter(9, balance = 10_000))
        assertEquals(1, quantityAfter(0, balance = 10_000))
        assertEquals(1, quantityAfter(-4, balance = 10_000))
        assertEquals(2, quantityAfter(5, balance = 1_200))
        assertEquals(1, quantityAfter(4, balance = 100))
    }

    @Test fun `changer la quantite efface l'ancien message`() {
        val after = preview.copy(notice = ShopNotice.InsufficientFunds(10)).withQuantity(2, balance = 10_000)
        assertNull(after.notice)
    }

    @Test fun `quantite sans effet hors apercu ou pendant le paiement`() {
        val rates = ShopUiState(sheet = ShopSheet.Rates(PackTier.GOLD))
        assertEquals(rates, rates.withQuantity(3, balance = 10_000))
        val paying = preview.copy(purchasing = true)
        assertEquals(paying, paying.withQuantity(3, balance = 10_000))
    }

    @Test fun `changement d'onglet ferme le panneau et change les prix`() {
        val after = preview.copy(notice = ShopNotice.BuyerChanged).withFamily(PackFamily.PEOPLE)
        assertEquals(PackFamily.PEOPLE, after.family)
        assertNull(after.sheet)
        assertNull(after.notice)
        assertEquals(450, after.offers.first().price.amount)
        assertEquals(500, ShopUiState().offers.first().price.amount)
    }

    @Test fun `changement d'onglet refuse pendant un paiement ou une ouverture`() {
        val paying = preview.copy(purchasing = true)
        assertEquals(paying, paying.withFamily(PackFamily.SERIES))
        val opening = ShopUiState(opening = true)
        assertEquals(opening, opening.withFamily(PackFamily.SERIES))
    }

    @Test fun `films par defaut, quatre packs par onglet`() {
        assertEquals(PackFamily.MOVIES, ShopUiState().family)
        PackFamily.entries.forEach { assertEquals(PackTier.entries, ShopUiState(family = it).offers.map { offer -> offer.tier }) }
    }

    @Test fun `regles d'un onglet lues dans ses raretes, tous types tant qu'elles se chargent`() {
        val withoutMythic = CardRarity.entries.toSet() - CardRarity.MYTHIC
        val state = ShopUiState(family = PackFamily.PEOPLE, rarities = mapOf(PackFamily.PEOPLE to withoutMythic))
        assertEquals(0f, com.saturne.cut.domain.gacha.PackOdds(state.rulesFor(PackTier.RUBY)).cardChancesPercent().getValue(CardRarity.MYTHIC))
        assertTrue(
            com.saturne.cut.domain.gacha.PackOdds(ShopUiState().rulesFor(PackTier.RUBY)).cardChancesPercent().getValue(CardRarity.MYTHIC) > 0f,
        )
    }
}
