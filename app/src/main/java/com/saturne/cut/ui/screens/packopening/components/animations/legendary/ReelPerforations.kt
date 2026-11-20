package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.floor

/** Barres sombres entre les images ; à grande vitesse elles s'étirent et pâlissent en traînées. */
@Composable
internal fun FrameSeparators(scroll: () -> Float, blur: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = scroll()
        val b = blur()
        val frameHeight = FrameHeight.toPx()
        val gap = lerp(FrameGap.toPx(), FrameHeight.toPx() * 0.6f, b)
        val alpha = lerp(0.85f, 0.4f, b)
        val centerY = size.height / 2f
        val framesAround = (size.height / frameHeight / 2f).toInt() + 3
        val base = floor(s).toInt()
        for (k in (base - framesAround)..(base + framesAround)) {
            val frameBottom = centerY + (s - k) * frameHeight + frameHeight / 2f
            val barTop = frameBottom - FrameGap.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = alpha), Color.Transparent),
                    startY = barTop - (gap - FrameGap.toPx()) / 2f,
                    endY = barTop + FrameGap.toPx() + (gap - FrameGap.toPx()) / 2f,
                ),
                topLeft = Offset(0f, barTop - (gap - FrameGap.toPx()) / 2f),
                size = Size(size.width, gap),
            )
            if (b < 0.5f) {
                drawLine(
                    LegendaryGold.copy(alpha = 0.35f * (1f - b * 2f)),
                    Offset(0f, barTop),
                    Offset(size.width, barTop),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

/** Perforations des deux bords ; à grande vitesse elles se fondent en deux traînées dorées. */
@Composable
internal fun PerforatedEdges(phase: () -> Float, blur: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val band = PerforationWidth.toPx()
        val step = 12.dp.toPx()
        val holeW = 5.dp.toPx()
        val holeH = 7.dp.toPx()
        val startY = phase() * step - step
        val b = blur()

        listOf(0f, size.width - band).forEach { bandX ->
            drawRect(Color(0xFF060509), Offset(bandX, 0f), Size(band, size.height))
            drawHoles(bandX, band, startY, step, holeW, holeH, 1f - b)
            if (b > 0f) {
                drawRect(
                    LegendaryGold.copy(alpha = 0.35f * b),
                    Offset(bandX + (band - holeW) / 2f, 0f),
                    Size(holeW, size.height),
                )
            }
        }
    }
}

private fun DrawScope.drawHoles(
    bandX: Float,
    band: Float,
    startY: Float,
    step: Float,
    holeW: Float,
    holeH: Float,
    alpha: Float,
) {
    if (alpha <= 0.01f) return
    var y = startY
    while (y < size.height) {
        val topLeft = Offset(bandX + (band - holeW) / 2f, y)
        drawRoundRect(Color(0xFF2A241A).copy(alpha = alpha), topLeft, Size(holeW, holeH), CornerRadius(1.5.dp.toPx()))
        drawRoundRect(
            color = LegendaryGold.copy(alpha = 0.5f * alpha),
            topLeft = topLeft,
            size = Size(holeW, holeH),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
            style = Stroke(width = 0.8.dp.toPx()),
        )
        y += step
    }
}
