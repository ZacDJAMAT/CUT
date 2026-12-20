package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.shop.PurchaseOutcome
import com.saturne.cut.domain.shop.ShopPackId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopUiStateTest {
    private val preview = ShopUiState(sheet = ShopSheet.Preview(ShopPackId.STANDARD))

    @Test fun `confirmation depuis l'apercu demarre l'achat et efface l'ancien message`() {
        val started = preview.copy(notice = ShopNotice.BuyerChanged).startPurchase()
        assertEquals(preview.copy(purchasing = true), started)
    }

    @Test fun `double confirmation ou ouverture en cours rien ne part`() {
        assertNull(preview.copy(purchasing = true).startPurchase())
        assertNull(preview.copy(opening = true).startPurchase())
        assertNull(ShopUiState().startPurchase())
        assertNull(ShopUiState(sheet = ShopSheet.Rates(ShopPackId.STANDARD)).startPurchase())
    }

    @Test fun `pack paye l'apercu se ferme et l'ouverture commence`() {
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
}
