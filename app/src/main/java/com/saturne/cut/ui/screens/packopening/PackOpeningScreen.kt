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
import androidx.compose.ui.geometry.Offset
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
import com.saturne.cut.ui.screens.packopening.components.animations.SymbolBackdrop
import com.saturne.cut.ui.screens.packopening.components.animations.preloadHiddenRarityArt
import com.saturne.cut.ui.screens.packopening.components.animations.preloadRevealSymbols
import com.saturne.cut.ui.screens.packopening.components.reveal.rememberRevealBackground

/**
 * Écran d'ouverture de pack. Orchestrateur : aucune logique complexe ici, juste l'aiguillage entre les phases.
 *
 * @param onFullScreenChange vrai quand l'appelant doit retirer sa barre de navigation pour laisser tout l'écran au pack :
 * dès l'approche du sachet pour la découpe, pendant la révélation des cartes et jusqu'à l'envoi dans la collection, qui
 * la fait revenir pour que les cartes y volent.
 * @param collectionTabCenter centre de l'onglet Collection dans la racine, cible de l'envoi des cartes (null s'il n'est pas mesuré).
 */
@Composable
fun PackOpeningScreen(
    onCatalogTransferStateChange: (Boolean) -> Unit = {},
    onFullScreenChange: (Boolean) -> Unit = {},
    collectionTabCenter: Offset? = null,
    viewModel: PackOpeningViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var isSendingToCatalog by remember { mutableStateOf(false) }
    var cardBounds by remember { mutableStateOf<Map<String, Rect>>(emptyMap()) }
    // Pack dont le sachet est approché pour la découpe : l'écran lui appartient déjà. Lié au pack plutôt qu'un booléen
    // à remettre à faux : le pack suivant (nouvel objet, dans la même émission que la phase) n'est jamais « approché »,
    // et la révélation prend le relais sans image intermédiaire, donc la barre de navigation ne clignote pas.
    var focusedPack by remember { mutableStateOf<BoosterPackResult?>(null) }
    val isPackFocused = state.phase == PackPhase.SEALED_PACK && focusedPack != null && focusedPack === state.currentPack
    // Sachet encore à l'écran après sa découpe, et ouverture passée d'un appui (la pile arrive alors sans entrée)
    var isPackExiting by remember { mutableStateOf(false) }
    var skippedOpening by remember { mutableStateOf(false) }
    // La pellicule légendaire se joue pendant la révélation : la barre y est déjà retirée
    val fullScreen = isPackFocused ||
        state.phase == PackPhase.CARD_REVEAL || (state.phase == PackPhase.SUMMARY && !isSendingToCatalog)
    LaunchedEffect(fullScreen) { onFullScreenChange(fullScreen) }

    // Si on quitte l'écran en pleine animation, la barre de navigation doit revenir
    DisposableEffect(Unit) {
        onDispose { onFullScreenChange(false) }
    }
    // Chrome des cartes cachées décodé dès l'ouverture de l'écran, bien avant l'arrivée de la première carte
    LaunchedEffect(Unit) {
        preloadHiddenRarityArt(context)
        // Tuile du fond à symboles, prête bien avant le premier fondu
        preloadRevealSymbols(context)
    }
    val revealBackground = rememberRevealBackground(state.phase)
    LaunchedEffect(state.phase) {
        if (state.phase == PackPhase.SEALED_PACK) {
            isSendingToCatalog = false
            skippedOpening = false
        }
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
        // En premier : sous tout le reste, et débordant sous les barres système
        SymbolBackdrop(revealBackground.state, screenColor = PackOpeningColors.Background)
        var isInteracting by remember { mutableStateOf(false) }
        var isCardAnimating by remember { mutableStateOf(false) }

        when (state.phase) {
            PackPhase.LOADING_POOL -> LoadingPoolView(Modifier.align(Alignment.Center))
            PackPhase.ERROR -> PoolErrorView(
                message = state.errorMessage,
                onRetry = viewModel::initializePool,
                modifier = Modifier.align(Alignment.Center)
            )
            // Le sachet est composé hors de l'aiguillage : il doit survivre au passage en révélation le temps de sortir
            PackPhase.SEALED_PACK -> Unit
            PackPhase.CARD_REVEAL -> {
                val pack = state.currentPack ?: return@Box
                CardStackRevealView(
                    pack = pack,
                    currentIndex = state.currentCardIndex,
                    isAutoSkipping = state.isAutoSkipping,
                    ownedCounts = state.ownedCounts,
                    newCardIds = state.newCardIdsInCurrentPack,
                    animateEntrance = !skippedOpening,
                    onCardTapOrSwipe = haptic.then(HapticFeedbackType.TextHandleMove, viewModel::nextCardOrSummary),
                    onInteractionChange = { isInteracting = it },
                    onAnimationStateChange = { isCardAnimating = it },
                    onBackgroundChange = revealBackground.onBackgroundChange,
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
                    collectionTabCenter = collectionTabCenter,
                    onCardBoundsChanged = { cardId, bounds ->
                        if (cardBounds[cardId] != bounds) cardBounds = cardBounds + (cardId to bounds)
                    },
                    onSendToCollection = haptic.then(HapticFeedbackType.LongPress) {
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

        // Par-dessus la pile pendant sa sortie : le corps descend pendant que la première carte monte
        val sealedPack = state.currentPack
        if (sealedPack != null && (state.phase == PackPhase.SEALED_PACK || isPackExiting)) {
            SealedPackLayer(
                pack = sealedPack,
                onCutTick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                onCut = haptic.then(HapticFeedbackType.LongPress, viewModel::onPackCut),
                onOpened = { skipped ->
                    skippedOpening = skipped
                    isPackExiting = true
                    viewModel.onPackTornOpen()
                },
                onExited = { isPackExiting = false },
                onFocusChange = { focused -> focusedPack = sealedPack.takeIf { focused } },
            )
        }

        Overlays(
            // Pendant la découpe et la révélation, l'écran appartient au booster puis aux cartes : ni titre ni barre
            showHud = state.phase != PackPhase.CARD_REVEAL && !isPackFocused,
            // Pas de « PASSER » tant que le sachet sort : il resterait dessiné par-dessus le récapitulatif
            showSkip = state.phase == PackPhase.CARD_REVEAL && !isPackExiting && !state.isAutoSkipping &&
                !isInteracting && !isCardAnimating,
            onSkip = haptic.then(HapticFeedbackType.LongPress, viewModel::skipToSummary),
        )
    }
}

/** Bilan du pack, puis envoi des cartes vers l'onglet Collection. */
@Composable
private fun SummaryPhase(
    pack: BoosterPackResult,
    state: PackOpeningUiState,
    isSendingToCatalog: Boolean,
    cardBounds: Map<String, Rect>,
    collectionTabCenter: Offset?,
    onCardBoundsChanged: (String, Rect) -> Unit,
    onSendToCollection: () -> Unit,
    onTransferFinished: () -> Unit,
) {
    PackSummaryView(
        pack = pack,
        ownedCounts = state.ownedCounts,
        newCardIds = state.newCardIdsInCurrentPack,
        onSendToCollection = onSendToCollection,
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
            targetInRoot = collectionTabCenter,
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
