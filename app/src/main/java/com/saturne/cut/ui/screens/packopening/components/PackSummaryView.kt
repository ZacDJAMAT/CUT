package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CardZoomOverlay
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.components.ZoomedCard
import com.saturne.cut.ui.components.clickableWithBounds
import com.saturne.cut.ui.screens.packopening.PackOpeningColors

@Composable
fun PackSummaryView(
    pack: BoosterPackResult,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onOpenAnother: () -> Unit,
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
            contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 0.dp),
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = if (hideCards) 0f else 1f }
        ) {
            // En-tête : Bilan du Booster (taille réduite, défile avec la page, masqué pendant l'animation finale)
            if (!hideCards) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "header") { SummaryHeader(pack.isGodPack) }
            }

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

            // Bouton Ouvrir un autre pack en bas de page (masqué pendant l'animation finale)
            if (!hideCards) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "open_another_button") { OpenAnotherButton(onOpenAnother) }
            }
        }

        zoomedCard?.let { zoomed ->
            CardZoomOverlay(zoomed = zoomed, onDismiss = { zoomedCard = null })
        }
    }
}

@Composable
private fun SummaryHeader(isGodPack: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isGodPack) "🔥 GOD PACK LÉGENDAIRE !" else "Bilan du Booster (5 cartes)",
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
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

@Composable
private fun OpenAnotherButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PackOpeningColors.Gold,
            contentColor = PackOpeningColors.Background
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 0.dp)
            .height(56.dp),
    ) {
        Icon(Icons.Default.AutoAwesome, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = "OUVRIR UN AUTRE PACK", fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
    }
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
