package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CardZoomOverlay
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.components.ZoomedCard
import com.saturne.cut.ui.components.clickableWithBounds
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay

private val SEND_BUTTON_TOP_PADDING_DP = 8.dp

/** Marge sous le bouton en fin de défilement : il ne colle pas au bas du téléphone. */
private val SUMMARY_BOTTOM_PADDING_DP = 32.dp

@Composable
fun PackSummaryView(
    pack: BoosterPackResult,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onSendToCollection: () -> Unit,
    modifier: Modifier = Modifier,
    onCardBoundsChanged: (String, Rect) -> Unit = { _, _ -> },
    hideCards: Boolean = false,
) {
    var zoomedCard by remember { mutableStateOf<ZoomedCard?>(null) }

    Box(modifier = modifier) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = SUMMARY_BOTTOM_PADDING_DP),
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (hideCards) 0f else 1f }
        ) {
            // Cartes en grille 2 colonnes ; un clic ouvre l'aperçu en grand
            items(pack.cards, key = { it.id }) { card ->
                SummaryCard(
                    card = card,
                    isNew = card.id in newCardIds,
                    ownedCount = ownedCounts[card.id] ?: 1,
                    hidden = hideCards,
                    onBoundsChanged = onCardBoundsChanged,
                    onClick = { bounds -> zoomedCard = ZoomedCard(card, bounds) },
                )
            }

            // Envoi des cartes dans la collection, en bas de page (masqué pendant l'animation d'envoi)
            if (!hideCards) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "send_to_collection_button") {
                    SendToCollectionButton(
                        bestRarity = pack.packGlowRarity,
                        onClick = onSendToCollection,
                        modifier = Modifier.padding(top = SEND_BUTTON_TOP_PADDING_DP),
                    )
                }
            }
        }

        zoomedCard?.let { zoomed ->
            CardZoomOverlay(zoomed = zoomed, onDismiss = { zoomedCard = null })
        }
    }
}

/** Carte du bilan ; sa position est remontée pour que l'animation vers le catalogue parte de là. */
@Composable
private fun SummaryCard(
    card: CutCardModel,
    isNew: Boolean,
    ownedCount: Int,
    hidden: Boolean,
    onBoundsChanged: (String, Rect) -> Unit,
    onClick: (Rect) -> Unit,
) {
    AnimatedVisibility(visible = true, enter = fadeIn() + scaleIn(initialScale = 0.85f)) {
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = if (hidden) Modifier else Modifier.onGloballyPositioned { onBoundsChanged(card.id, it.rectInRoot()) },
        ) {
            if (!hidden) {
                CutCard(card = card, modifier = Modifier.fillMaxWidth().clickableWithBounds(onClick))
                if (card.rarity == CardRarity.MYTHIC) MythicCardAuraOverlay(card.id, Modifier.matchParentSize())
                OwnershipCornerBadge(isNew = isNew, ownedCount = ownedCount)
            }
        }
    }
}

/** Pastille verte des nouvelles cartes, ou nombre d'exemplaires possédés pour un doublon. */
@Composable
private fun BoxScope.OwnershipCornerBadge(isNew: Boolean, ownedCount: Int) {
    val badgeModifier = Modifier
        .align(Alignment.TopEnd)
        .offset(x = 2.dp, y = (-2).dp)
    if (isNew) SummaryNewBadge(modifier = badgeModifier) else SummaryDuplicateBadge(count = ownedCount, modifier = badgeModifier)
}

/** Rectangle occupé dans la racine (position + taille, sans rognage par les parents). */
private fun LayoutCoordinates.rectInRoot(): Rect {
    val position = positionInRoot()
    return Rect(
        left = position.x,
        top = position.y,
        right = position.x + size.width,
        bottom = position.y + size.height,
    )
}
