package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.PackStockRepository
import com.saturne.cut.data.repository.WalletRepository
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.wallet.Currency
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Ce que la découpe d'un sachet acquiert : les cartes de [pack] (toutes celles du groupe), la pity laissée par le
 * dernier pack, [packCount] packs retirés du stock et les billets des doublons.
 *
 * @param owner propriétaire (`PackOwner`) pour qui le pack a été tiré ; sa pity seule avance
 */
internal class PackCommitOrder(
    val pack: BoosterPackResult,
    val packCount: Int,
    val owner: String?,
    val isStarter: Boolean,
    val duplicateBillets: Int,
)

/** Écritures de la découpe, lancées avant l'animation : quitter en pleine révélation ne fait rien perdre. */
internal class PackCommit(
    private val collectionRepository: CollectionRepository,
    private val gachaPrefs: GachaStatePrefs,
    private val packStock: PackStockRepository,
    private val walletRepository: WalletRepository,
) {
    /**
     * Lance les écritures ; le travail renvoyé couvre les cartes, la pity et le stock (le prochain sachet l'attend). Le
     * retrait du stock n'attend pas les cartes : l'animation ne dépend pas du réseau.
     */
    fun launch(scope: CoroutineScope, order: PackCommitOrder): Job {
        val persist = scope.launch {
            // Toutes les cartes du groupe en un seul appel : une seule écriture dans la collection
            launch {
                collectionRepository.addCardsToCollection(order.pack.cards)
                // Seul un pack ordinaire fait avancer la pity, celle du propriétaire pour qui il a été tiré
                if (!order.isStarter && order.owner != null) gachaPrefs.save(order.pack.updatedState, order.owner)
            }
            // Un pack ordinaire coupé sort du stock ; un stock baissé entre-temps ne reprend pas les cartes données
            if (!order.isStarter) launch { packStock.consume(order.packCount) }
        }
        // Les billets des doublons sont crédités maintenant, comme les cartes : quitter en plein bilan ne fait rien perdre
        if (order.duplicateBillets > 0) scope.launch { walletRepository.credit(Currency.BILLET, order.duplicateBillets) }
        return persist
    }
}
