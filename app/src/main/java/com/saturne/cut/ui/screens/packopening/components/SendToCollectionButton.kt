package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.battle.mythic.rememberMythicTime
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCardSurge
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.SURGE_SETTLED
import com.saturne.cut.ui.theme.toPalette

/**
 * Hauteur minimale : en grande police, le libellé passe sur deux lignes et le bouton grandit avec lui. Lue aussi par le
 * bilan pour décider s'il reste la place de fixer le bouton en bas.
 */
internal val SEND_BUTTON_MIN_HEIGHT_DP = 60.dp
private val BORDER_DP = 1.5.dp
private val ICON_SIZE_DP = 20.dp
private val ICON_LABEL_SPACING_DP = 8.dp
private val CONTENT_PADDING_DP = 16.dp

/** Marge verticale du contenu : un libellé sur deux lignes ne touche pas les bords du bouton. */
private val CONTENT_VERTICAL_PADDING_DP = 8.dp
private val LABEL_FONT_SIZE_SP = 15.sp
private val LABEL_LETTER_SPACING_SP = 0.5.sp
private const val LABEL_MAX_LINES = 2
private const val PRESSED_SCALE = 0.95f
private const val PRESS_ANIMATION_MS = 80
private const val LABEL_OUTLINE_PX = 4f

/** Part de l'accent mêlée au haut du dégradé (reflet) et de noir mêlée au bas (profondeur). */
private const val GRADIENT_HIGHLIGHT = 0.35f
private const val GRADIENT_SHADE = 0.4f

/** Graine fixe de la décharge mythique du bouton : mêmes éclairs à chaque affichage. */
private const val BUTTON_SURGE_SEED = 0.37f

/**
 * Bouton du bilan qui envoie les cartes du pack dans la collection. Il prend la couleur de la meilleure carte du pack
 * ([bestRarity]) et la forme d'une carte ; pour une mythique, il s'embrase et crépite comme la carte mythique révélée.
 * L'icône est celle de l'onglet Collection, où partent les cartes.
 */
@Composable
fun SendToCollectionButton(bestRarity: CardRarity, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(CardDimensions.Corner)
    val palette = remember(bestRarity) { bestRarity.toPalette() }
    val brush = remember(palette) {
        Brush.verticalGradient(
            listOf(
                lerp(palette.background, palette.accent, GRADIENT_HIGHLIGHT),
                palette.background,
                lerp(palette.background, Color.Black, GRADIENT_SHADE),
            )
        )
    }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, tween(PRESS_ANIMATION_MS), label = "sendPress")

    // L'échelle « pressé » s'applique au bouton et à sa décharge ensemble. La surface cliquable fixe la taille (hauteur
    // minimale, plus haute si le libellé passe sur deux lignes) ; la décharge, en matchParentSize, suit cette taille.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = SEND_BUTTON_MIN_HEIGHT_DP)
                .clip(shape)
                .background(brush)
                .border(BORDER_DP, palette.accent.copy(alpha = 0.85f), shape)
                .clickable(interactionSource = source, indication = ripple(), role = Role.Button, onClick = onClick),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = CONTENT_PADDING_DP, vertical = CONTENT_VERTICAL_PADDING_DP),
            ) {
                Icon(Icons.Default.Collections, contentDescription = null, tint = Color.White, modifier = Modifier.size(ICON_SIZE_DP))
                Spacer(Modifier.width(ICON_LABEL_SPACING_DP))
                OutlinedLabel(stringResource(R.string.pack_send_to_collection))
            }
        }
        if (bestRarity == CardRarity.MYTHIC) MythicButtonSurge(Modifier.matchParentSize())
    }
}

/**
 * Décharge de la carte mythique déjà installée : lueur pulsante et arcs électriques. Sans embrasement d'arrivée : la
 * carte mythique a déjà eu le sien, le bouton ne fait que le prolonger.
 */
@Composable
private fun MythicButtonSurge(modifier: Modifier) {
    val time = rememberMythicTime(active = true, motion = true)
    MythicCardSurge(BUTTON_SURGE_SEED, time, { SURGE_SETTLED }, modifier)
}

/**
 * Texte blanc à contour noir net : lisible sur toutes les couleurs de rareté. Contour et remplissage partagent les mêmes
 * paramètres de mise en page, sinon leurs retours à la ligne divergeraient en grande police.
 */
@Composable
private fun OutlinedLabel(text: String) {
    Box(contentAlignment = Alignment.Center) {
        Text(
            text, color = Color.Black, fontSize = LABEL_FONT_SIZE_SP, fontWeight = FontWeight.Black,
            letterSpacing = LABEL_LETTER_SPACING_SP, textAlign = TextAlign.Center,
            maxLines = LABEL_MAX_LINES, overflow = TextOverflow.Ellipsis,
            style = TextStyle(drawStyle = Stroke(width = LABEL_OUTLINE_PX, join = StrokeJoin.Round)),
        )
        Text(
            text, color = Color.White, fontSize = LABEL_FONT_SIZE_SP, fontWeight = FontWeight.Black,
            letterSpacing = LABEL_LETTER_SPACING_SP, textAlign = TextAlign.Center,
            maxLines = LABEL_MAX_LINES, overflow = TextOverflow.Ellipsis,
        )
    }
}
