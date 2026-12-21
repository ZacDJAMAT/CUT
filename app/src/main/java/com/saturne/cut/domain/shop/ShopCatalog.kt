package com.saturne.cut.domain.shop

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

/** Pack proposé en boutique : un niveau et son prix unitaire. */
data class ShopOffer(val tier: PackTier, val price: ShopPrice)

/** Catalogue de la boutique : source unique des packs et de leurs prix. Tous les packs sont mixtes et payés en statuettes. */
object ShopCatalog {
    /** Packs achetables en une seule fois. */
    const val MAX_PACKS_PER_PURCHASE = 5

    /** Les 4 packs, dans l'ordre du carrousel. */
    fun offers(): List<ShopOffer> = PackTier.entries.map { ShopOffer(it, price(it)) }

    /** Prix d'un pack de niveau [tier], en statuettes. */
    fun price(tier: PackTier): ShopPrice {
        val statuettes = when (tier) {
            PackTier.STANDARD -> 5
            PackTier.GOLD -> 12
            PackTier.DIAMOND -> 25
            PackTier.RUBY -> 50
        }
        return ShopPrice(Currency.STATUETTE, statuettes)
    }
}
