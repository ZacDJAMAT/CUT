package com.saturne.cut.domain.shop

import com.saturne.cut.domain.wallet.Currency

/** Packs de la boutique, dans l'ordre du carrousel. */
enum class ShopPackId { STANDARD, GOLD, DIAMOND, RUBY }

/** Prix d'un pack : [amount] unités de [currency]. */
data class ShopPrice(val currency: Currency, val amount: Int) {
    init {
        require(amount > 0) { "Un prix est strictement positif : $amount" }
    }
}

/** Pack proposé en boutique ; sans [price], il n'est pas encore en vente (« Bientôt disponible »). */
data class ShopOffer(val id: ShopPackId, val price: ShopPrice?) {
    val forSale: Boolean get() = price != null
}

/** Catalogue de la boutique : source unique des packs et de leurs prix. */
object ShopCatalog {
    /** Prix du pack Standard, en billets. */
    const val STANDARD_PRICE_BILLETS = 1_000

    val offers: List<ShopOffer> = listOf(
        ShopOffer(ShopPackId.STANDARD, ShopPrice(Currency.BILLET, STANDARD_PRICE_BILLETS)),
        // Contenu et prix pas encore décidés : visibles, jamais achetables
        ShopOffer(ShopPackId.GOLD, price = null),
        ShopOffer(ShopPackId.DIAMOND, price = null),
        ShopOffer(ShopPackId.RUBY, price = null),
    )

    fun offer(id: ShopPackId): ShopOffer = offers.first { it.id == id }
}
