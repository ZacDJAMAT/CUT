package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.ui.components.EditIconButton
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.collection.ShowcasePicker
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.LocalCardZoom
import com.saturne.cut.ui.components.LocalZoomedCardId
import com.saturne.cut.ui.components.ScaledCutCard
import com.saturne.cut.ui.components.ZoomedCard
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.clickableWithBounds
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay
import com.saturne.cut.ui.screens.profile.ProfileShowcase

private val SLOT_SPACING = 6.dp
private val EMPTY_SLOT_CORNER = 6.dp
private val EMPTY_SLOT_BORDER_WIDTH = 1.dp
private const val EMPTY_SLOT_ALPHA = 0.35f

/**
 * Vitrine du profil : cinq emplacements côte à côte, remplis dans l'ordre, et un crayon qui ouvre l'éditeur. Un toucher sur une carte l'ouvre en grand
 * ([LocalCardZoom]) ; la vignette se cache pendant l'aperçu, comme dans la galerie.
 */
@Composable
fun ShowcaseRow(
    showcase: ProfileShowcase,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomCard = LocalCardZoom.current
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // Crayon au-dessus du coin haut droit des cartes ; le titre reste centré sur la rangée
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                SheetTitle("Vitrine", SheetColors.Accent)
            }
            EditIconButton(onEdit, stringResource(R.string.edit_showcase), Modifier.align(Alignment.TopEnd))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SLOT_SPACING)) {
            repeat(ShowcasePicker.SHOWCASE_SIZE) { index ->
                val card = showcase.cards.getOrNull(index)
                Box(Modifier.weight(1f)) {
                    if (card == null) EmptySlot() else ShowcaseCard(card) { bounds -> zoomCard(ZoomedCard(card, bounds)) }
                }
            }
        }
    }
}

@Composable
private fun ShowcaseCard(card: CutCardModel, onClick: (Rect) -> Unit) {
    val zoomed = LocalZoomedCardId.current == card.id
    Box {
        ScaledCutCard(card = card, modifier = Modifier.fillMaxWidth().alpha(if (zoomed) 0f else 1f).clickableWithBounds(onClick))
        if (card.rarity == CardRarity.MYTHIC && !zoomed) MythicCardAuraOverlay(cardId = card.id, modifier = Modifier.matchParentSize())
    }
}

/** Emplacement libre : la vitrine compte moins de cinq cartes. */
@Composable
internal fun EmptySlot() {
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(CardDimensions.ASPECT_RATIO)
            .alpha(EMPTY_SLOT_ALPHA)
            .border(EMPTY_SLOT_BORDER_WIDTH, BattleColors.CinemaSilver, RoundedCornerShape(EMPTY_SLOT_CORNER)),
    )
}
