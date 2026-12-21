package com.saturne.cut.ui.screens.shop

import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackRules
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.shop.PurchaseOutcome
import com.saturne.cut.domain.shop.ShopCatalog
import com.saturne.cut.domain.shop.ShopOffer

/** Panneau ouvert par-dessus le carrousel. */
sealed interface ShopSheet {
    /** Aperçu avant paiement de [quantity] packs de niveau [tier] : il faut y confirmer pour acheter. */
    data class Preview(val tier: PackTier, val quantity: Int = 1) : ShopSheet

    /** Taux et garanties du pack de niveau [tier]. */
    data class Rates(val tier: PackTier) : ShopSheet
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
    /** Onglet affiché : le type de cartes des 4 packs. */
    val family: PackFamily = PackFamily.MOVIES,
    /** Raretés qui ont des cartes, par type (lues une fois en base) : les taux affichés en dépendent. */
    val rarities: Map<PackFamily, Set<CardRarity>> = emptyMap(),
    val sheet: ShopSheet? = null,
    /** Paiement confirmé, en cours : aucune autre confirmation n'est acceptée. */
    val purchasing: Boolean = false,
    val notice: ShopNotice? = null,
    /** Un lot payé est en cours d'ouverture : le carrousel laisse la place à l'écran d'ouverture. */
    val opening: Boolean = false,
) {
    /** Les 4 packs du type affiché. */
    val offers: List<ShopOffer> get() = ShopCatalog.offers(family)

    /** Règles d'un pack de [tier] pour le type affiché : celles du tirage (catalogue complet tant que les raretés se chargent). */
    fun rulesFor(tier: PackTier): PackRules = PackRules.forRarities(tier, rarities[family] ?: CardRarity.entries.toSet())
}

/** Plus grande quantité proposée : jusqu'à [ShopCatalog.MAX_PACKS_PER_PURCHASE], dans la limite du solde (1 au moins). */
internal fun maxQuantity(balance: Int, unitPrice: Int): Int = (balance / unitPrice).coerceIn(1, ShopCatalog.MAX_PACKS_PER_PURCHASE)

/** Quantité de l'aperçu ramenée dans 1..[maxQuantity] ; sans effet hors aperçu ou pendant le paiement. */
internal fun ShopUiState.withQuantity(quantity: Int, balance: Int): ShopUiState {
    val preview = sheet as? ShopSheet.Preview ?: return this
    if (purchasing) return this
    val max = maxQuantity(balance, ShopCatalog.price(preview.tier, family).amount)
    return copy(sheet = preview.copy(quantity = quantity.coerceIn(1, max)), notice = null)
}

/** Changement d'onglet : refusé pendant un paiement ou une ouverture ; le panneau et le message ne suivent pas. */
internal fun ShopUiState.withFamily(family: PackFamily): ShopUiState =
    if (purchasing || opening) this else copy(family = family, sheet = null, notice = null)

/** « Payer » confirmé dans l'aperçu : null si aucun achat ne doit partir (pas d'aperçu, achat ou ouverture en cours). */
internal fun ShopUiState.startPurchase(): ShopUiState? {
    if (sheet !is ShopSheet.Preview || purchasing || opening) return null
    return copy(purchasing = true, notice = null)
}

/** Issue de l'achat : un lot payé ferme l'aperçu et part à l'ouverture ; sinon l'aperçu reste ouvert avec son message. */
internal fun ShopUiState.afterPurchase(outcome: PurchaseOutcome<*>): ShopUiState = when (outcome) {
    is PurchaseOutcome.Bought -> copy(purchasing = false, sheet = null, notice = null, opening = true)
    else -> copy(purchasing = false, notice = outcome.toNotice() ?: notice)
}

/** Message de l'aperçu pour un achat qui n'a pas abouti ; null quand il n'y a rien à dire. */
internal fun PurchaseOutcome<*>.toNotice(): ShopNotice? = when (this) {
    is PurchaseOutcome.InsufficientFunds -> ShopNotice.InsufficientFunds(missing)
    is PurchaseOutcome.Failed -> ShopNotice.Failed(charged)
    PurchaseOutcome.BuyerChanged -> ShopNotice.BuyerChanged
    is PurchaseOutcome.Bought, PurchaseOutcome.AlreadyBuying, PurchaseOutcome.InvalidQuantity -> null
}
