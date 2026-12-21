package com.saturne.cut.ui.screens.shop

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.shop.ShopCatalog
import com.saturne.cut.domain.gacha.PackOdds
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.screens.packopening.PackOpeningColors
import com.saturne.cut.ui.screens.packopening.PackOpeningScreen
import com.saturne.cut.ui.screens.packopening.PackOpeningViewModel
import com.saturne.cut.ui.screens.shop.components.PackRatesSheet
import com.saturne.cut.ui.screens.shop.components.PreviewOrder
import com.saturne.cut.ui.screens.shop.components.PurchasePreviewSheet
import com.saturne.cut.ui.screens.shop.components.ShopCarousel
import com.saturne.cut.ui.screens.shop.components.ShopOfferDetails
import kotlin.random.Random

/** Clé de l'écran d'ouverture de la boutique : distinct de celui de l'onglet Boosters et de son sachet gratuit. */
private const val SHOP_OPENING_KEY = "shop-opening"

private val SHOP_HORIZONTAL_PADDING_DP = 20.dp
private val SHOP_BOTTOM_PADDING_DP = 4.dp

/**
 * Onglet Boutique : carrousel des 4 packs mixtes et leur panneau, ou, une fois un lot payé, l'écran
 * d'ouverture des boosters en mode boutique (même découpe, même révélation, même bilan). Paramètres repris de [PackOpeningScreen].
 */
@Composable
fun ShopScreen(
    onCatalogTransferStateChange: (Boolean) -> Unit = {},
    onFullScreenChange: (Boolean) -> Unit = {},
    collectionTabCenter: Offset? = null,
    viewModel: ShopViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState { PackTier.entries.size }
    if (state.opening) {
        val application = LocalContext.current.applicationContext as Application
        val opening: PackOpeningViewModel = viewModel(key = SHOP_OPENING_KEY) {
            PackOpeningViewModel(application, Random.Default, viewModel.opening)
        }
        PackOpeningScreen(
            onCatalogTransferStateChange = onCatalogTransferStateChange,
            onFullScreenChange = onFullScreenChange,
            collectionTabCenter = collectionTabCenter,
            hudTitle = stringResource(R.string.tab_shop),
            onPackFinished = viewModel::onOpeningFinished,
            viewModel = opening,
        )
        return
    }
    val wallet by viewModel.wallet.collectAsState()
    ShopCatalogPage(state, pagerState, viewModel::onPayRequested, viewModel::onRatesRequested)
    ShopSheets(state, wallet, viewModel::onQuantityChanged, viewModel::onPaymentConfirmed, viewModel::onSheetDismissed)
}

@Composable
private fun ShopCatalogPage(
    state: ShopUiState,
    pagerState: PagerState,
    onPay: (PackTier) -> Unit,
    onShowRates: (PackTier) -> Unit,
) {
    val offer = state.offers[pagerState.currentPage]
    // Fond de l'onglet Boosters : l'ouverture d'un lot payé s'y enchaîne sans changement de teinte.
    // Marge de la barre système gardée, comme l'onglet Boosters : nulle sous la barre de navigation de l'app
    Column(Modifier.fillMaxSize().background(PackOpeningColors.Background).navigationBarsPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth()) {
            // Le carrousel prend toute la hauteur libre : le sachet y est centré verticalement
            ShopCarousel(state.offers, pagerState, Modifier.weight(1f).fillMaxWidth())
            ShopOfferDetails(
                tier = offer.tier,
                guaranteed = state.rulesFor(offer.tier).guaranteed,
                price = offer.price,
                onPay = { onPay(offer.tier) },
                onShowRates = { onShowRates(offer.tier) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = SHOP_HORIZONTAL_PADDING_DP).padding(bottom = SHOP_BOTTOM_PADDING_DP),
            )
        }
    }
}

@Composable
private fun ShopSheets(
    state: ShopUiState,
    wallet: Wallet,
    onQuantityChange: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (val sheet = state.sheet) {
        null -> Unit
        is ShopSheet.Preview -> {
            val unitPrice = ShopCatalog.price(sheet.tier)
            PurchasePreviewSheet(
                order = PreviewOrder(sheet.tier, state.rulesFor(sheet.tier).guaranteed, unitPrice, sheet.quantity, wallet[unitPrice.currency]),
                purchasing = state.purchasing,
                notice = state.notice,
                onQuantityChange = onQuantityChange,
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }
        is ShopSheet.Rates -> PackRatesSheet(sheet.tier, PackOdds(state.rulesFor(sheet.tier)), onDismiss)
    }
}
