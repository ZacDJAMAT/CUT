package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.shop.PurchaseOutcome
import com.saturne.cut.domain.shop.ShopCatalog
import com.saturne.cut.domain.shop.ShopOffer
import com.saturne.cut.domain.shop.ShopPackId

/** Panneau ouvert par-dessus le carrousel. */
sealed interface ShopSheet {
    /** Aperçu avant paiement : il faut y confirmer pour acheter. */
    data class Preview(val id: ShopPackId) : ShopSheet

    /** Taux et garanties du pack. */
    data class Rates(val id: ShopPackId) : ShopSheet
}

/** Message de l'aperçu après une tentative d'achat qui n'a pas abouti. */
sealed interface ShopNotice {
    /** Le solde ne suffisait plus au moment du paiement. */
    data class InsufficientFunds(val missing: Int) : ShopNotice

    /** Achat interrompu ; [charged] vrai si le prix n'a pas pu être rendu. */
    data class Failed(val charged: Boolean) : ShopNotice

    /** Le compte a changé avant le paiement : rien n'a été débité. */
    data object BuyerChanged : ShopNotice
}

data class ShopUiState(
    val offers: List<ShopOffer> = ShopCatalog.offers,
    val sheet: ShopSheet? = null,
    /** Paiement confirmé, en cours : aucune autre confirmation n'est acceptée. */
    val purchasing: Boolean = false,
    val notice: ShopNotice? = null,
    /** Un pack payé est en cours d'ouverture : le carrousel laisse la place à l'écran d'ouverture. */
    val opening: Boolean = false,
)

/** « Payer » confirmé dans l'aperçu : null si aucun achat ne doit partir (pas d'aperçu, achat ou ouverture en cours). */
internal fun ShopUiState.startPurchase(): ShopUiState? {
    if (sheet !is ShopSheet.Preview || purchasing || opening) return null
    return copy(purchasing = true, notice = null)
}

/** Issue de l'achat : un pack payé ferme l'aperçu et part à l'ouverture ; sinon l'aperçu reste ouvert avec son message. */
internal fun ShopUiState.afterPurchase(outcome: PurchaseOutcome<*>): ShopUiState = when (outcome) {
    is PurchaseOutcome.Bought -> copy(purchasing = false, sheet = null, notice = null, opening = true)
    else -> copy(purchasing = false, notice = outcome.toNotice() ?: notice)
}

/** Message de l'aperçu pour un achat qui n'a pas abouti ; null quand il n'y a rien à dire. */
internal fun PurchaseOutcome<*>.toNotice(): ShopNotice? = when (this) {
    is PurchaseOutcome.InsufficientFunds -> ShopNotice.InsufficientFunds(missing)
    is PurchaseOutcome.Failed -> ShopNotice.Failed(charged)
    PurchaseOutcome.BuyerChanged -> ShopNotice.BuyerChanged
    is PurchaseOutcome.Bought, PurchaseOutcome.AlreadyBuying, PurchaseOutcome.NotForSale -> null
}
