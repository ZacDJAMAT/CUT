package com.saturne.cut.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.ImageLoader
import coil.request.ImageRequest
import com.saturne.cut.data.repository.LegendaryInfoRepository
import com.saturne.cut.ui.screens.packopening.components.animations.preloadHiddenRarityArt
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.launch
import com.saturne.cut.ui.screens.packopening.PackOpeningViewModel
import com.saturne.cut.ui.screens.packopening.PackPhase
import com.saturne.cut.ui.screens.packopening.components.CardStackRevealView
import com.saturne.cut.ui.screens.packopening.components.CatalogTransferAnimation
import com.saturne.cut.ui.screens.packopening.components.PackSummaryView
import com.saturne.cut.ui.screens.packopening.components.SealedBoosterPackView
import com.saturne.cut.ui.screens.packopening.components.TopGachaHud

// =========================================================================
// COMPOSANT PRINCIPAL : PACK OPENING SCREEN
// Orchestrateur : aucune logique complexe ici, juste l'aiguillage.
// =========================================================================

@Composable
fun PackOpeningScreen(
    onCatalogTransferStateChange: (Boolean) -> Unit = {},
    /** Vrai pendant l'animation légendaire plein écran : l'appelant masque sa barre de navigation. */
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
        if (state.phase == PackPhase.SEALED_PACK) {
            isSendingToCatalog = false
        }
    }

    // Pré-charge les 5 affiches TMDB dans le cache de Coil dès que le sachet apparaît !
    LaunchedEffect(state.currentPack) {
        val pack = state.currentPack ?: return@LaunchedEffect
        val imageLoader = ImageLoader(context)
        pack.slots.forEach { slot ->
            if (slot.card.rarity == CardRarity.LEGENDARY || slot.card.rarity == CardRarity.MYTHIC) {
                // Détails (pays, dates, durée) chargés d'avance pour la révélation légendaire
                launch { LegendaryInfoRepository.load(slot.card) }
            }
            slot.card.imageUrl?.let { url ->
                imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
            slot.card.backdropUrl?.let { url ->
                imageLoader.enqueue(ImageRequest.Builder(context).data(url).build())
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A090F))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // HUD (Compteur & Pity) affiché PAR-DESSUS le contenu principal
        var isInteracting by remember { mutableStateOf(false) }
        var isCardAnimating by remember { mutableStateOf(false) }

        when (state.phase) {
            PackPhase.LOADING_POOL -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = Color(0xFFBF9A4A))
                    Text(
                        text = "Préparation des bobines TMDB...",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
            }

            PackPhase.ERROR -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = state.errorMessage ?: "Erreur inconnue",
                        color = Color(0xFFF0B8B0),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { viewModel.initializePool() }) {
                        Text("Réessayer")
                    }
                }
            }

            PackPhase.SEALED_PACK -> {
                val pack = state.currentPack ?: return@Box
                SealedBoosterPackView(
                    glowRarity = pack.packGlowRarity,
                    isGodPack = pack.isGodPack,
                    onTearOpen = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.onPackTornOpen()
                    },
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
                    onCardTapOrSwipe = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.nextCardOrSummary()
                    },
                    onInteractionChange = { interacting ->
                        isInteracting = interacting
                    },
                    onImmersiveChange = onImmersiveChange,
                    onAnimationStateChange = { animating ->
                        isCardAnimating = animating
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            PackPhase.SUMMARY -> {
                val pack = state.currentPack ?: return@Box
                PackSummaryView(
                    pack = pack,
                    ownedCounts = state.ownedCounts,
                    newCardIds = state.newCardIdsInCurrentPack,
                    onOpenAnother = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        isSendingToCatalog = true
                        onCatalogTransferStateChange(true)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp),
                    onCardBoundsChanged = { cardId, bounds ->
                        if (cardBounds[cardId] != bounds) {
                            cardBounds = cardBounds + (cardId to bounds)
                        }
                    },
                    hideCards = isSendingToCatalog,
                )

                if (isSendingToCatalog) {
                    CatalogTransferAnimation(
                        pack = pack,
                        sourceBounds = cardBounds,
                        onFinished = {
                            onCatalogTransferStateChange(false)
                            viewModel.prepareNextPack()
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = !isInteracting && !isCardAnimating,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopGachaHud(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
            )
        }

        androidx.compose.animation.AnimatedVisibility(
            visible = state.phase == PackPhase.CARD_REVEAL && !state.isAutoSkipping && !isInteracting && !isCardAnimating,
            enter = androidx.compose.animation.fadeIn(),
            exit = androidx.compose.animation.fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 18.dp)
        ) {
            TextButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.skipToSummary()
                },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Text("PASSER", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Default.FastForward,
                    contentDescription = "Passer",
                    modifier = Modifier.height(16.dp)
                )
            }
        }
    }
}
