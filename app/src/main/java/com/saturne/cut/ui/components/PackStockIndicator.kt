package com.saturne.cut.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.gacha.model.PackStock

/** Taille du sachet de l'onglet Boosters (`BoosterPackTemplate`), dont la miniature est la réduction. */
private val TEMPLATE_WIDTH_DP = 270.dp
private val TEMPLATE_HEIGHT_DP = 465.dp

/** Hauteur de la miniature ; sa largeur garde les proportions du vrai sachet. */
private val MINI_PACK_HEIGHT_DP = 30.dp
private val MINI_PACK_WIDTH_DP = MINI_PACK_HEIGHT_DP * (TEMPLATE_WIDTH_DP.value / TEMPLATE_HEIGHT_DP.value)

/** Pas entre deux miniatures : elles se chevauchent pour tenir dans l'en-tête. */
private val MINI_PACK_STEP_DP = 9.dp

/** Ombre portée par une miniature sur celle de derrière : largeur et opacité au bord du sachet. */
private val PACK_SHADOW_WIDTH_DP = 4.dp
private const val PACK_SHADOW_ALPHA = 0.55f

private val TIMER_FONT_SIZE_SP = 9.sp

/** Grande police : le compte à rebours grandit jusqu'à ce facteur, pas au-delà, pour tenir dans 56 dp. */
private const val TIMER_MAX_FONT_SCALE = 1.3f

private val TIMER_COLOR = Color(0xFFE3E4E8)
private val TIMER_BACKGROUND = Color(0xD93A3B42)
private val TIMER_CORNER_DP = 4.dp
private val TIMER_PADDING_H_DP = 3.dp

/** Débord du compte à rebours au-delà du coin bas droit des sachets, qu'il recouvre en partie. */
private val TIMER_OVERHANG_X_DP = 8.dp
private val TIMER_OVERHANG_Y_DP = 3.dp

/**
 * Packs du joueur dans l'en-tête : une miniature du sachet de l'onglet Boosters par pack en réserve, un peu superposées,
 * et en bas à droite, par-dessus, le temps avant le prochain pack (« 03:54 ») quand il en manque. Stock pas encore connu : rien.
 */
@Composable
fun PackStockIndicator(stock: PackStock, modifier: Modifier = Modifier) {
    val (count, nextPackAtMs) = when (stock) {
        PackStock.Unknown -> return
        is PackStock.Limited -> stock.available to stock.nextPackAtMs
    }
    val remainingMs = rememberRemainingMs(nextPackAtMs)
    val countdown = remainingMs?.let(::formatCountdown)
    val packs = pluralStringResource(R.plurals.pack_stock_description, count, count)
    val description = if (countdown != null) stringResource(R.string.pack_stock_next_in, packs, countdown) else packs
    Box(modifier.clearAndSetSemantics { contentDescription = description }) {
        if (count > 0) MiniPackStack(count)
        if (countdown != null) {
            Text(
                countdown,
                color = TIMER_COLOR,
                fontSize = cappedFontSize(TIMER_FONT_SIZE_SP),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = if (count > 0) TIMER_OVERHANG_X_DP else 0.dp, y = if (count > 0) TIMER_OVERHANG_Y_DP else 0.dp)
                    .background(TIMER_BACKGROUND, RoundedCornerShape(TIMER_CORNER_DP))
                    .padding(horizontal = TIMER_PADDING_H_DP),
            )
        }
    }
}

/**
 * [count] miniatures superposées, la première devant à gauche. Le sachet n'est composé et dessiné qu'une fois, par la
 * miniature la plus en arrière (dessinée la première) : il est enregistré dans [GraphicsLayer], que les autres
 * redessinent réduit, au lieu de recomposer cinq fois un sachet de 270 x 465 dp dans un en-tête présent sur tous les onglets.
 */
@Composable
private fun MiniPackStack(count: Int) {
    val layer = rememberGraphicsLayer()
    val width: Dp = MINI_PACK_WIDTH_DP + MINI_PACK_STEP_DP * (count - 1)
    Box(Modifier.size(width, MINI_PACK_HEIGHT_DP)) {
        RecordingMiniPack(layer, Modifier.offset(x = MINI_PACK_STEP_DP * (count - 1)))
        for (index in count - 2 downTo 0) {
            MiniPackCopy(layer, Modifier.offset(x = MINI_PACK_STEP_DP * index).castShadowRight())
        }
    }
}

/** Le vrai sachet, réduit à la taille de la miniature, qui s'enregistre dans [layer] à taille réelle avant de s'afficher. */
@Composable
private fun RecordingMiniPack(layer: GraphicsLayer, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val templateSize = with(density) { IntSize(TEMPLATE_WIDTH_DP.roundToPx(), TEMPLATE_HEIGHT_DP.roundToPx()) }
    Box(modifier.size(MINI_PACK_WIDTH_DP, MINI_PACK_HEIGHT_DP)) {
        BoosterPackTemplate(
            style = BoosterStyle.Silver,
            modifier = Modifier
                .graphicsLayer {
                    val factor = MINI_PACK_HEIGHT_DP.toPx() / TEMPLATE_HEIGHT_DP.toPx()
                    scaleX = factor
                    scaleY = factor
                    transformOrigin = TransformOrigin(0f, 0f)
                }
                // Le sachet garde sa taille réelle dans la miniature, sans être contraint par elle
                .wrapContentSize(Alignment.TopStart, unbounded = true)
                .drawWithContent {
                    layer.record(templateSize) { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                },
        )
    }
}

/** Autre miniature : l'image enregistrée par [RecordingMiniPack], dessinée à la même échelle. */
@Composable
private fun MiniPackCopy(layer: GraphicsLayer, modifier: Modifier = Modifier) {
    Canvas(modifier.size(MINI_PACK_WIDTH_DP, MINI_PACK_HEIGHT_DP)) {
        if (layer.size.height == 0) return@Canvas
        val factor = size.height / layer.size.height
        scale(factor, factor, pivot = Offset.Zero) { drawLayer(layer) }
    }
}

/**
 * Ombre douce à droite de la miniature, dessinée sur celle de derrière (déjà peinte) : la superposition se lit mieux.
 * Le dessin déborde volontairement des limites de la miniature.
 */
private fun Modifier.castShadowRight(): Modifier = drawBehind {
    val width = PACK_SHADOW_WIDTH_DP.toPx()
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Black.copy(alpha = PACK_SHADOW_ALPHA), Color.Transparent),
            startX = size.width - width / 2,
            endX = size.width + width,
        ),
        topLeft = Offset(size.width - width / 2, 0f),
        size = Size(width * 1.5f, size.height),
    )
}

/** Taille de police qui suit la grande police jusqu'à [TIMER_MAX_FONT_SCALE], pas au-delà. */
@Composable
private fun cappedFontSize(base: TextUnit): TextUnit {
    val fontScale = LocalDensity.current.fontScale
    return base * (minOf(fontScale, TIMER_MAX_FONT_SCALE) / fontScale)
}

@Preview(backgroundColor = 0xFF0A090F, showBackground = true, name = "Packs de l'en-tête")
@Composable
private fun PackStockIndicatorPreview() = Column {
    PackStockIndicator(PackStock.Limited(5, null))
    PackStockIndicator(PackStock.Limited(3, System.currentTimeMillis() + 300_000L))
    PackStockIndicator(PackStock.Limited(0, System.currentTimeMillis() + 300_000L))
}
