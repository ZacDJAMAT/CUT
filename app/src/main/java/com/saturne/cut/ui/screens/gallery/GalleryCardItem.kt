package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.saturne.cut.R
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.CardGridDefaults
import com.saturne.cut.ui.components.LocalZoomedCardId
import com.saturne.cut.ui.components.ScaledCutCard
import com.saturne.cut.ui.components.ZoomedCard
import com.saturne.cut.ui.components.clickableWithBounds
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay

/** Opacité d'une carte non possédée, et de la décharge rubis d'une mythique non possédée. */
private const val UNOWNED_ALPHA = 0.3f

/** Grille adaptative des cartes de la galerie (deux colonnes sur téléphone, davantage sur tablette). */
@Composable
internal fun GalleryGrid(cards: List<GalleryCard>, onCardClick: (GalleryCard, Rect) -> Unit, modifier: Modifier = Modifier) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(CardGridDefaults.MinCellWidth),
        contentPadding = PaddingValues(CardGridDefaults.ContentPadding),
        horizontalArrangement = Arrangement.spacedBy(CardGridDefaults.HorizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(CardGridDefaults.VerticalSpacing),
        modifier = modifier.fillMaxSize()
    ) {
        items(items = cards, key = { it.card.id }) { galleryCard ->
            GalleryCardItem(galleryCard) { bounds -> onCardClick(galleryCard, bounds) }
        }
    }
}

/**
 * Une carte de la galerie. Si elle n'est pas possédée, elle est assombrie, et la décharge d'une mythique avec elle ;
 * cet état est donné aux lecteurs d'écran sans texte visible.
 */
@Composable
private fun GalleryCardItem(galleryCard: GalleryCard, onClick: (Rect) -> Unit) {
    val notOwned = stringResource(R.string.collection_card_not_owned)
    Box {
        // La carte ouverte en grand a quitté sa place
        val zoomed = LocalZoomedCardId.current == galleryCard.card.id
        ScaledCutCard(
            card = galleryCard.card,
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (zoomed) 0f else galleryCard.ownedAlpha())
                .semantics { if (!galleryCard.owned) stateDescription = notOwned }
                .clickableWithBounds(onClick)
        )
        if (galleryCard.card.rarity == CardRarity.MYTHIC && !zoomed) {
            MythicCardAuraOverlay(
                cardId = galleryCard.card.id,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = galleryCard.ownedAlpha()
                        // Atténue chaque tracé sans calque intermédiaire : la lueur reste additive sur la carte
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                    },
            )
        }
    }
}

private fun GalleryCard.ownedAlpha(): Float = if (owned) 1f else UNOWNED_ALPHA

/** Aperçu en grand depuis la vignette, qui part de son opacité actuelle. */
internal fun GalleryCard.zoomedFrom(bounds: Rect) = ZoomedCard(card, bounds, originAlpha = ownedAlpha())
