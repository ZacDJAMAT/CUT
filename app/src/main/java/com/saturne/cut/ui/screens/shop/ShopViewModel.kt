package com.saturne.cut.ui.screens.shop

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.shop.PackPurchase
import com.saturne.cut.domain.shop.PurchaseOutcome
import com.saturne.cut.domain.shop.ShopCatalog
import com.saturne.cut.domain.shop.ShopPackId
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.screens.packopening.DrawnPack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Boutique : carrousel des packs, aperçu avant paiement, achat. Le pack payé est écrit dans la collection avant d'être
 * remis à l'écran d'ouverture ([opening]) ; le stock de recharge de l'onglet Boosters n'est jamais touché.
 */
class ShopViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.appContainer
    private val purchase = PackPurchase(
        ShopPurchaseSteps(
            localRepository = LocalCardRepository(application),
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

    /** Pack payé en cours d'ouverture, lu par l'écran d'ouverture en mode boutique ; null hors ouverture. */
    internal val opening: StateFlow<DrawnPack?> = _opening.asStateFlow()

    /** Bouton « Payer » du carrousel : n'achète rien, ouvre l'aperçu. */
    fun onPayRequested(id: ShopPackId) {
        if (!ShopCatalog.offer(id).forSale) return
        _uiState.update { if (it.purchasing || it.opening) it else it.copy(sheet = ShopSheet.Preview(id), notice = null) }
    }

    fun onRatesRequested(id: ShopPackId) {
        _uiState.update { if (it.purchasing) it else it.copy(sheet = ShopSheet.Rates(id)) }
    }

    /** Panneau fermé (geste, « Retour », « Annuler ») : refusé pendant le paiement, dont l'issue s'affiche dans l'aperçu. */
    fun onSheetDismissed() {
        _uiState.update { if (it.purchasing) it else it.copy(sheet = null, notice = null) }
    }

    /** « Payer » dans l'aperçu : seul geste qui achète. Une seconde confirmation pendant le paiement est ignorée. */
    fun onPaymentConfirmed() {
        val preview = _uiState.value.sheet as? ShopSheet.Preview ?: return
        val started = _uiState.value.startPurchase() ?: return
        _uiState.value = started
        viewModelScope.launch {
            val outcome = purchase.buy(ShopCatalog.offer(preview.id))
            // Les deux flux changent ensemble : l'ouverture remplace l'aperçu sans image intermédiaire
            if (outcome is PurchaseOutcome.Bought) _opening.value = outcome.pack
            _uiState.update { it.afterPurchase(outcome) }
        }
    }

    /** Les cartes du pack payé sont parties dans la collection : retour au carrousel. */
    fun onOpeningFinished() {
        _opening.value = null
        _uiState.update { it.copy(opening = false) }
    }
}
