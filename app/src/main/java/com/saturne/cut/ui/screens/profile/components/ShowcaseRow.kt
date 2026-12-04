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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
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
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardAuraOverlay
import com.saturne.cut.ui.screens.profile.ProfileShowcase

private val SLOT_SPACING = 6.dp
private val STAGE_PADDING = 16.dp
private val STAGE_CORNER = 16.dp
private val STAGE_BORDER_WIDTH = 1.dp
private const val STAGE_BORDER_ALPHA = 0.08f
private const val STAGE_LIGHT_ALPHA = 0.14f
private val EMPTY_SLOT_CORNER = 6.dp
private val EMPTY_SLOT_BORDER_WIDTH = 1.dp
private const val EMPTY_SLOT_ALPHA = 0.35f

/**
 * Vitrine du profil, seul moment riche de la page : cinq places fixes sur une scène éclairée, le titre et le crayon de
 * l'éditeur sur une même ligne. Un toucher sur une carte l'ouvre en grand ([LocalCardZoom]) ; la vignette se cache pendant
 * l'aperçu, comme dans la galerie.
 */
@Composable
fun ShowcaseRow(
    showcase: ProfileShowcase,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomCard = LocalCardZoom.current
    Column(modifier.fillMaxWidth().showcaseStage().padding(start = STAGE_PADDING, end = STAGE_PADDING / 2, bottom = STAGE_PADDING)) {
        // Le crayon garde sa zone de toucher de 48 dp : la marge de droite de la scène est réduite d'autant
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Vitrine",
                color = BattleColors.OnDark,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            EditIconButton(onEdit, stringResource(R.string.edit_showcase))
        }
        Row(Modifier.padding(end = STAGE_PADDING / 2).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(SLOT_SPACING)) {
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

/**
 * Scène de la vitrine, comme celle du deck : pétrole éclairé d'un projecteur ambré venu du haut, coins arrondis et filet
 * discret. Partagée avec l'éditeur de vitrine.
 */
internal fun Modifier.showcaseStage(): Modifier {
    val shape = RoundedCornerShape(STAGE_CORNER)
    return clip(shape)
        .drawWithCache {
            val base = Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol))
            val light = Brush.radialGradient(
                listOf(BattleColors.CinemaAmber.copy(alpha = STAGE_LIGHT_ALPHA), Color.Transparent),
                center = Offset(size.width / 2f, 0f),
                radius = size.width * 0.75f,
            )
            onDrawBehind {
                drawRect(base)
                drawRect(light)
            }
        }
        .border(STAGE_BORDER_WIDTH, BattleColors.OnDark.copy(alpha = STAGE_BORDER_ALPHA), shape)
}
