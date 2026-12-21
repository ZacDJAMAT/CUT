package com.saturne.cut.domain.shop

import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.wallet.Currency

/** Prix d'un pack : [amount] unités de [currency]. */
data class ShopPrice(val currency: Currency, val amount: Int) {
    init {
        require(amount > 0) { "Un prix est strictement positif : $amount" }
    }

    /** Prix de [quantity] packs, sans remise ; échoue plutôt que de déborder. */
    operator fun times(quantity: Int): ShopPrice = ShopPrice(currency, Math.multiplyExact(amount, quantity))
}

/** Pack proposé en boutique : un niveau et son prix unitaire pour le type affiché. */
data class ShopOffer(val tier: PackTier, val price: ShopPrice)

/** Catalogue de la boutique : source unique des packs et de leurs prix. */
object ShopCatalog {
    /** Packs achetables en une seule fois. */
    const val MAX_PACKS_PER_PURCHASE = 5

    /** Les 4 packs du type [family], dans l'ordre du carrousel. */
    fun offers(family: PackFamily): List<ShopOffer> = PackTier.entries.map { ShopOffer(it, price(it, family)) }

    /**
     * Prix d'un pack de niveau [tier] et de type [family], en billets. Les Personnages coûtent moins cher : leur pool n'a
     * aucune Mythique. Chaque prix dépasse les billets que rapportent en moyenne ses doublons (`DuplicateRewardBalanceTest`).
     */
    fun price(tier: PackTier, family: PackFamily): ShopPrice {
        val billets = when (family) {
            PackFamily.MOVIES, PackFamily.SERIES -> when (tier) {
                PackTier.STANDARD -> 500
                PackTier.GOLD -> 1_200
                PackTier.DIAMOND -> 2_500
                PackTier.RUBY -> 5_000
            }
            PackFamily.PEOPLE -> when (tier) {
                PackTier.STANDARD -> 450
                PackTier.GOLD -> 1_000
                PackTier.DIAMOND -> 2_000
                PackTier.RUBY -> 4_000
            }
        }
        return ShopPrice(Currency.BILLET, billets)
    }
}
