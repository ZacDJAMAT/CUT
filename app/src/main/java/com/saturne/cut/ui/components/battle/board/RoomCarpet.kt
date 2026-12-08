package com.saturne.cut.ui.components.battle.board

import androidx.compose.foundation.Canvas
import com.saturne.cut.ui.components.battle.BattleColors
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

/* Tapis rouge déroulé vers le camp qui mène la salle. */
/**
 * Tapis rouge de chaque moitié de salle : il part de la stèle et se déroule vers le bord de son camp,
 * le rouleau en tête d'avance. [mineProgress] et [theirsProgress] vont de 0 (roulé) à 1 (déroulé).
 */
@Composable
internal fun RoomCarpet(mineProgress: Float, theirsProgress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        // Le tapis rentre de 12 dp sous la stèle : les coins coupés du haut et du bas ne laissent plus de vide
        val stelaHalf = (42.dp - 12.dp).toPx()
        val carpetW = size.width * 0.9f
        val left = (size.width - carpetW) / 2f
        val centerY = size.height / 2f
        drawCarpetHalf(left, carpetW, centerY + stelaHalf, towardBottom = true, progress = mineProgress)
        drawCarpetHalf(left, carpetW, centerY - stelaHalf, towardBottom = false, progress = theirsProgress)
    }
}

private fun DrawScope.drawCarpetHalf(left: Float, width: Float, anchorY: Float, towardBottom: Boolean, progress: Float) {
    if (progress <= 0f) return
    val reach = if (towardBottom) size.height - anchorY else anchorY
    val length = reach * progress
    val leadY = if (towardBottom) anchorY + length else anchorY - length
    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFFA11C2C), Color(0xFF6E0F1A))),
        topLeft = Offset(left, minOf(anchorY, leadY)),
        size = androidx.compose.ui.geometry.Size(width, length),
    )
    // Ornementure dorée : filets sur les bords gauche et droit uniquement (pas de bord contre la stèle)
    val gold = BattleColors.Gold
    val top = minOf(anchorY, leadY)
    val inset = 3.dp.toPx()
    for (x in listOf(left, left + width)) {
        drawLine(gold, Offset(x, top), Offset(x, top + length), strokeWidth = 1.5.dp.toPx())
    }
    for (x in listOf(left + inset, left + width - inset)) {
        drawLine(gold.copy(alpha = 0.6f), Offset(x, top), Offset(x, top + length), strokeWidth = 0.6.dp.toPx())
    }
    drawCarpetRoll(left, width, leadY, towardBottom)
}

/**
 * Rouleau de tapis vu de côté : cylindre horizontal ombré de haut en bas, ombre portée sur le tapis,
 * et galons dorés près des extrémités.
 */
private fun DrawScope.drawCarpetRoll(left: Float, width: Float, centerY: Float, towardBottom: Boolean) {
    val radius = 8.dp.toPx()
    val right = left + width
    val dir = if (towardBottom) 1f else -1f

    // Ombre portée sur le tapis, côté stèle
    val shadowH = 12.dp.toPx()
    val shadowFar = centerY - dir * (radius + shadowH)
    val shadowNear = centerY - dir * radius
    drawRect(
        brush = Brush.verticalGradient(
            colors = if (towardBottom) listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f))
            else listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent),
            startY = minOf(shadowFar, shadowNear),
            endY = maxOf(shadowFar, shadowNear),
        ),
        topLeft = Offset(left, minOf(shadowFar, shadowNear)),
        size = Size(width, shadowH),
    )

    // Corps cylindrique : ombre, reflet net près du haut, retour de lumière en bas
    val top = centerY - radius
    val bodyBrush = Brush.verticalGradient(
        0f to Color(0xFF3A060D),
        0.22f to Color(0xFFB8283A),
        0.34f to Color(0xFFF0586A),
        0.5f to Color(0xFFB01C2E),
        0.82f to Color(0xFF560A14),
        0.93f to Color(0xFF7A1424),
        1f to Color(0xFF2A0409),
        startY = top,
        endY = centerY + radius,
    )
    drawRoundRect(
        brush = bodyBrush,
        topLeft = Offset(left, top),
        size = Size(width, radius * 2f),
        cornerRadius = CornerRadius(1.5.dp.toPx()),
    )

    // Mêmes filets dorés que le tapis (bord 1,5 dp + filet fin à 3 dp), ombrés comme le cylindre
    val inset = 3.dp.toPx()
    val gildBrush = Brush.verticalGradient(
        0f to GildDark,
        0.3f to GildLight,
        0.6f to BattleColors.Gold,
        1f to GildDark,
        startY = top,
        endY = centerY + radius,
    )
    for (x in listOf(left, right)) {
        drawLine(gildBrush, Offset(x, top), Offset(x, top + radius * 2f), strokeWidth = 1.5.dp.toPx())
    }
    for (x in listOf(left + inset, right - inset)) {
        drawLine(gildBrush, Offset(x, top), Offset(x, top + radius * 2f), strokeWidth = 0.6.dp.toPx(), alpha = 0.6f)
    }

    // Fine ligne de lumière sur le dessus
    drawLine(
        color = Color.White.copy(alpha = 0.28f),
        start = Offset(left + radius * 0.6f, top + radius * 0.62f),
        end = Offset(right - radius * 0.6f, top + radius * 0.62f),
        strokeWidth = 1.dp.toPx(),
    )
}
