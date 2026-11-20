package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import kotlin.math.sqrt

/**
 * Effets dessinés sur la carte elle-même (pivote avec elle) :
 * voile blanc, balayage diagonal, liseré lumineux et éclat au sommet.
 */
@Composable
fun EpicCardFlashOverlay(
    progress: Float,
    modifier: Modifier = Modifier,
    tint: RevealTint = EpicTint,
) {
    Canvas(modifier = modifier.requiredSize(width = CardDimensions.Width, height = CardDimensions.Height)) {
        val corner = CardDimensions.Corner.toPx()
        val clip = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner, corner))
        }
        clipPath(clip) {
            drawWash(progress, tint)
            drawDiagonalSweep(progress, tint)
            drawEdgeGlow(progress, tint, corner)
        }
        drawTopGlint(progress)
    }
}

private fun DrawScope.drawWash(progress: Float, tint: RevealTint) {
    val wash = bump(0.47f, 0.56f, 0.68f, progress)
    if (wash > 0f) drawRect(color = tint.flash, alpha = wash * 0.6f)
}

/** Balayage diagonal haut-gauche -> bas-droite. */
private fun DrawScope.drawDiagonalSweep(progress: Float, tint: RevealTint) {
    val sweepT = ((progress - 0.46f) / 0.18f).coerceIn(0f, 1f)
    if (sweepT <= 0f || sweepT >= 1f) return
    val span = (size.width + size.height) / sqrt(2f)
    val center = lerpFloat(-0.2f * span, 1.2f * span, sweepT)
    val halfBand = 0.18f * span
    val start = (center - halfBand) / sqrt(2f)
    val end = (center + halfBand) / sqrt(2f)
    drawRect(
        brush = Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to tint.flash.copy(alpha = 0.85f),
            1f to Color.Transparent,
            start = Offset(start, start),
            end = Offset(end, end),
        ),
    )
}

private fun DrawScope.drawEdgeGlow(progress: Float, tint: RevealTint, corner: Float) {
    val edgeGlow = haloIntensity(progress)
    if (edgeGlow <= 0f) return
    drawRoundRect(
        color = tint.flash,
        cornerRadius = CornerRadius(corner, corner),
        style = Stroke(width = 4.dp.toPx()),
        alpha = edgeGlow * 0.9f,
    )
}

private fun DrawScope.drawTopGlint(progress: Float) {
    val glint = bump(0.58f, 0.63f, 0.72f, progress)
    if (glint <= 0f) return
    drawSparkle(
        center = Offset(size.width * 0.5f, 0f),
        radius = 34.dp.toPx() * glint,
        color = Color.White,
        alpha = glint,
    )
}
