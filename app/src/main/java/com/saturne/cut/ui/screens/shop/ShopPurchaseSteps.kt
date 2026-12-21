package com.saturne.cut.ui.screens.shop

import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.data.repository.PackStockRepository
import com.saturne.cut.data.repository.WalletRepository
import com.saturne.cut.domain.shop.PurchaseOrder
import com.saturne.cut.domain.shop.PurchaseSteps
import com.saturne.cut.domain.shop.ShopPrice
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.ui.screens.packopening.DrawnPack
import com.saturne.cut.ui.screens.packopening.OrdinaryPackDraw

/**
 * Étapes d'un achat en boutique, branchées sur les mêmes données qu'un pack de l'onglet Boosters : même tirage, même
 * pity, mêmes billets de doublons. Le stock de recharge n'est que lu (propriétaire courant), jamais consommé.
 */
internal class ShopPurchaseSteps(
    private val localRepository: LocalCardRepository,
    private val collectionRepository: CollectionRepository,
    private val gachaPrefs: GachaStatePrefs,
    private val walletRepository: WalletRepository,
    private val packStock: PackStockRepository,
) : PurchaseSteps<DrawnPack> {
    private val ordinaryDraw = OrdinaryPackDraw(localRepository, collectionRepository, gachaPrefs)

    /** Billets attendus juste après le débit : le portefeuille affiché peut ne pas l'avoir encore reçu à l'écriture. */
    private var billetsAfterSpend = 0

    override fun balance(currency: Currency): Int = walletRepository.wallet.value[currency]

    override fun buyer(): String = packStock.source.value.owner

    /** Les packs sont tirés dans le pool du type commandé, avec les règles de leur niveau, l'un après l'autre. */
    override suspend fun draw(buyer: String, order: PurchaseOrder): DrawnPack =
        ordinaryDraw.draw(buyer, localRepository.getOrLoadRarityIdPool(order.family).getOrThrow(), order.tier, order.quantity)

    override suspend fun spend(price: ShopPrice, buyer: String): Result<Unit> {
        billetsAfterSpend = balance(Currency.BILLET) - if (price.currency == Currency.BILLET) price.amount else 0
        return walletRepository.spendFor(buyer, price.currency, price.amount)
    }

    override suspend fun store(pack: DrawnPack, buyer: String): DrawnPack {
        // Seule étape qui rend le prix si elle échoue : les cartes sont ce que le joueur a payé (tout le lot)
        collectionRepository.addCardsToCollection(pack.revealPack.cards)
        // Comme un pack de l'onglet Boosters : l'état du dernier pack du lot est gardé, les doublons rapportent leurs billets
        runCatching { gachaPrefs.save(pack.revealPack.updatedState, buyer) }
        // Point de départ du compteur du bilan : le plus bas des deux, le solde affiché pouvant précéder le débit
        val billetsBefore = minOf(walletRepository.wallet.value.billets, billetsAfterSpend).coerceAtLeast(0)
        val rewards = pack.ownership.duplicateRewards.values.sum()
        if (rewards > 0) walletRepository.creditFor(buyer, Currency.BILLET, rewards)
        return pack.withBilletsBefore(billetsBefore)
    }

    override suspend fun refund(price: ShopPrice, buyer: String): Result<Unit> =
        walletRepository.creditFor(buyer, price.currency, price.amount)
}
