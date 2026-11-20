package com.saturne.cut.ui.screens.packopening

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.screens.packopening.components.CardStackRevealView
import com.saturne.cut.ui.screens.packopening.components.CatalogTransferAnimation
import com.saturne.cut.ui.screens.packopening.components.PackSummaryView
import com.saturne.cut.ui.screens.packopening.components.SealedBoosterPackView
import com.saturne.cut.ui.screens.packopening.components.animations.preloadHiddenRarityArt

/**
 * Écran d'ouverture de pack. Orchestrateur : aucune logique complexe ici, juste l'aiguillage entre les phases.
 *
 * @param onImmersiveChange vrai pendant l'animation légendaire plein écran : l'appelant masque sa barre de navigation.
 */
@Composable
fun PackOpeningScreen(
    onCatalogTransferStateChange: (Boolean) -> Unit = {},
    onImmersiveChange: (Boolean) -> Unit = {},
    viewModel: PackOpeningViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var isSendingToCatalog by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf<Map<String, Rect>>(emptyMap()) }

    // Si on quitte l'écran en pleine animation, la barre de navigation doit revenir
    DisposableEffect(Unit) {
        onDispose { onImmersiveChange(false) }
    }
    // Chrome des cartes cachées décodé dès l'ouverture de l'écran, bien avant l'arrivée de la première carte
    LaunchedEffect(Unit) { preloadHiddenRarityArt(context) }
    LaunchedEffect(state.phase) {
        if (state.phase == PackPhase.SEALED_PACK) isSendingToCatalog = false
    }
    LaunchedEffect(state.currentPack) {
        state.currentPack?.let { preloadPackAssets(context, it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PackOpeningColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        var isInteracting by remember { mutableStateOf(false) }
        var isCardAnimating by remember { mutableStateOf(false) }

        when (state.phase) {
            PackPhase.LOADING_POOL -> LoadingPoolView(Modifier.align(Alignment.Center))
            PackPhase.ERROR -> PoolErrorView(
                message = state.errorMessage,
                onRetry = viewModel::initializePool,
                modifier = Modifier.align(Alignment.Center)
            )
            PackPhase.SEALED_PACK -> {
                val pack = state.currentPack ?: return@Box
                SealedBoosterPackView(
                    glowRarity = pack.packGlowRarity,
                    isGodPack = pack.isGodPack,
                    onTearOpen = haptic.then(HapticFeedbackType.LongPress, viewModel::onPackTornOpen),
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            PackPhase.CARD_REVEAL -> {
                val pack = state.currentPack ?: return@Box
                CardStackRevealView(
                    pack = pack,
                    currentIndex = state.currentCardIndex,
                    isAutoSkipping = state.isAutoSkipping,
                    ownedCounts = state.ownedCounts,
                    newCardIds = state.newCardIdsInCurrentPack,
                    onCardTapOrSwipe = haptic.then(HapticFeedbackType.TextHandleMove, viewModel::nextCardOrSummary),
                    onInteractionChange = { isInteracting = it },
                    onImmersiveChange = onImmersiveChange,
                    onAnimationStateChange = { isCardAnimating = it },
                    modifier = Modifier.fillMaxSize()
                )
            }
            PackPhase.SUMMARY -> {
                val pack = state.currentPack ?: return@Box
                SummaryPhase(
                    pack = pack,
                    state = state,
                    isSendingToCatalog = isSendingToCatalog,
                    cardBounds = cardBounds,
                    onCardBoundsChanged = { cardId, bounds ->
                        if (cardBounds[cardId] != bounds) cardBounds = cardBounds + (cardId to bounds)
                    },
                    onOpenAnother = haptic.then(HapticFeedbackType.LongPress) {
                        isSendingToCatalog = true
                        onCatalogTransferStateChange(true)
                    },
                    onTransferFinished = {
                        onCatalogTransferStateChange(false)
                        viewModel.prepareNextPack()
                    },
                )
            }
        }

        Overlays(
            showHud = !isInteracting && !isCardAnimating,
            showSkip = state.phase == PackPhase.CARD_REVEAL && !state.isAutoSkipping && !isInteracting && !isCardAnimating,
            onSkip = haptic.then(HapticFeedbackType.LongPress, viewModel::skipToSummary),
        )
    }
}

/** Bilan du pack, puis envoi des cartes vers le catalogue quand on en ouvre un autre. */
@Composable
private fun SummaryPhase(
    pack: BoosterPackResult,
    state: PackOpeningUiState,
    isSendingToCatalog: Boolean,
    cardBounds: Map<String, Rect>,
    onCardBoundsChanged: (String, Rect) -> Unit,
    onOpenAnother: () -> Unit,
    onTransferFinished: () -> Unit,
) {
    PackSummaryView(
        pack = pack,
        ownedCounts = state.ownedCounts,
        newCardIds = state.newCardIdsInCurrentPack,
        onOpenAnother = onOpenAnother,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 64.dp),
        onCardBoundsChanged = onCardBoundsChanged,
        hideCards = isSendingToCatalog,
    )
    if (isSendingToCatalog) {
        CatalogTransferAnimation(
            pack = pack,
            sourceBounds = cardBounds,
            onFinished = onTransferFinished,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** HUD (titre) et bouton « PASSER », affichés par-dessus le contenu principal. */
@Composable
private fun BoxScope.Overlays(showHud: Boolean, showSkip: Boolean, onSkip: () -> Unit) {
    FadingHud(visible = showHud, modifier = Modifier.align(Alignment.TopCenter))
    SkipToSummaryButton(
        visible = showSkip,
        onClick = onSkip,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 16.dp, bottom = 18.dp)
    )
}

/** Retour haptique [type] puis [action]. */
private fun HapticFeedback.then(type: HapticFeedbackType, action: () -> Unit): () -> Unit = {
    performHapticFeedback(type)
    action()
}
