package com.saturne.cut.ui.screens.shop

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.shop.PackPurchase
import com.saturne.cut.domain.shop.PurchaseOrder
import com.saturne.cut.domain.shop.PurchaseOutcome
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.screens.packopening.DrawnPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Boutique : onglets par type de cartes, carrousel des 4 packs, aperçu avant paiement (1 à 5 packs), achat. Le lot payé
 * est écrit dans la collection avant d'être remis à l'écran d'ouverture ([opening]) ; le stock de recharge de l'onglet Boosters n'est jamais touché.
 */
class ShopViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.appContainer
    private val localRepository = LocalCardRepository(application)
    private val purchase = PackPurchase(
        ShopPurchaseSteps(
            localRepository = localRepository,
            collectionRepository = CollectionRepository(application),
            gachaPrefs = GachaStatePrefs(application),
            walletRepository = container.walletRepository,
            packStock = container.packStock,
        ),
    )

    /** Portefeuille du joueur : l'aperçu y lit le solde actuel et le solde après paiement. */
    val wallet: StateFlow<Wallet> = container.walletRepository.wallet

    private val _uiState = MutableStateFlow(ShopUiState())
    val uiState: StateFlow<ShopUiState> = _uiState.asStateFlow()

    private val _opening = MutableStateFlow<DrawnPack?>(null)

    /** Lot payé en cours d'ouverture, lu par l'écran d'ouverture en mode boutique ; null hors ouverture. */
    internal val opening: StateFlow<DrawnPack?> = _opening.asStateFlow()

    init {
        loadRarities()
    }

    /** Raretés de chaque type, lues une fois : les taux affichés sont ceux du tirage dans le pool du type. */
    private fun loadRarities() {
        viewModelScope.launch {
            PackFamily.entries.forEach { family ->
                localRepository.getOrLoadRarityIdPool(family).onSuccess { pool ->
                    val present = pool.filterValues { it.isNotEmpty() }.keys
                    _uiState.update { it.copy(rarities = it.rarities + (family to present)) }
                }
            }
        }
    }

    /** Onglet d'un type de cartes : refusé pendant un paiement ou une ouverture. */
    fun onFamilySelected(family: PackFamily) {
        _uiState.update { it.withFamily(family) }
    }

    /** Bouton « Payer » du carrousel : n'achète rien, ouvre l'aperçu à 1 pack. */
    fun onPayRequested(tier: PackTier) {
        _uiState.update { if (it.purchasing || it.opening) it else it.copy(sheet = ShopSheet.Preview(tier), notice = null) }
    }

    fun onRatesRequested(tier: PackTier) {
        _uiState.update { if (it.purchasing) it else it.copy(sheet = ShopSheet.Rates(tier)) }
    }

    /** Quantité choisie dans l'aperçu : bornée à 1..5 et au nombre de packs que le solde paie. */
    fun onQuantityChanged(quantity: Int) {
        _uiState.update { it.withQuantity(quantity, wallet.value.billets) }
    }

    /** Panneau fermé (geste, « Retour », « Annuler ») : refusé pendant le paiement, dont l'issue s'affiche dans l'aperçu. */
    fun onSheetDismissed() {
        _uiState.update { if (it.purchasing) it else it.copy(sheet = null, notice = null) }
    }

    /** « Payer » dans l'aperçu : seul geste qui achète. Une seconde confirmation pendant le paiement est ignorée. */
    fun onPaymentConfirmed() {
        val preview = _uiState.value.sheet as? ShopSheet.Preview ?: return
        val started = _uiState.value.startPurchase() ?: return
        val order = PurchaseOrder(preview.tier, started.family, preview.quantity)
        _uiState.value = started
        viewModelScope.launch {
            val outcome = purchase.buy(order)
            // Les deux flux changent ensemble : l'ouverture remplace l'aperçu sans image intermédiaire
            if (outcome is PurchaseOutcome.Bought) _opening.value = outcome.pack
            _uiState.update { it.afterPurchase(outcome) }
        }
    }

    /** Les cartes du lot payé sont parties dans la collection : retour au carrousel. */
    fun onOpeningFinished() {
        _opening.value = null
        _uiState.update { it.copy(opening = false) }
    }
}
