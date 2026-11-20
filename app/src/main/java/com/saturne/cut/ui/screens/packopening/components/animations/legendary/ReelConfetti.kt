package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.screens.packopening.components.animations.smoothstep
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private class ConfettiPiece(
    /** Point de départ et vitesse, en dp et dp/s, relatifs au centre de la pellicule. */
    val x0: Float,
    val y0: Float,
    val vx: Float,
    val vy: Float,
    /** Délai (s) avant de tomber, pour que les confettis arrivent en flux et non d'un bloc. */
    val delay: Float,
    val sway: Float,
    val width: Float,
    val height: Float,
    val angle: Float,
    val spin: Float,
    val flutter: Float,
    val color: Color,
)

private val ConfettiColors = listOf(
    Color(0xFFFFC94D), Color(0xFFFFF1B8), Color(0xFFFFD54F), Color(0xFFE6A800),
    Color(0xFFFFE082), Color(0xFFFFB300), Color(0xFFFFF6D6),
)

private const val CONFETTI_SECONDS = 2.6f
private const val CONFETTI_GRAVITY = 260f
/** Demi-largeur et demi-hauteur de la zone visible une fois la carte zoomée (en dp, repère de la carte). */
private const val CONFETTI_HALF_WIDTH = 115f
private const val CONFETTI_HALF_HEIGHT = 250f

/**
 * Pluie de confettis dorés à chaque impact d'info : ils entrent par le haut et par les deux côtés de la pellicule,
 * tombent en tournant, en papillonnant et en se balançant, puis s'effacent.
 */
@Composable
internal fun ConfettiBurst(impact: Int, modifier: Modifier = Modifier) {
    val time = remember { Animatable(CONFETTI_SECONDS) }
    val pieces = remember(impact) {
        val random = Random(impact * 7919)
        List(90) {
            val fromTop = random.nextFloat() < 0.55f
            val side = if (random.nextBoolean()) -1f else 1f
            ConfettiPiece(
                x0 = if (fromTop) (random.nextFloat() * 2f - 1f) * CONFETTI_HALF_WIDTH else side * (CONFETTI_HALF_WIDTH + 6f),
                y0 = if (fromTop) -CONFETTI_HALF_HEIGHT - random.nextFloat() * 30f
                else -CONFETTI_HALF_HEIGHT + random.nextFloat() * (CONFETTI_HALF_HEIGHT * 1.1f),
                // Par les côtés, ils entrent vers l'intérieur ; par le haut, ils dérivent légèrement
                vx = if (fromTop) (random.nextFloat() - 0.5f) * 70f else -side * (70f + random.nextFloat() * 130f),
                vy = 40f + random.nextFloat() * 120f,
                delay = random.nextFloat() * 0.25f,
                sway = random.nextFloat() * 2f * PI.toFloat(),
                width = 4f + random.nextFloat() * 5f,
                height = 6f + random.nextFloat() * 8f,
                angle = random.nextFloat() * 360f,
                spin = (random.nextFloat() - 0.5f) * 900f,
                flutter = 4f + random.nextFloat() * 8f,
                color = ConfettiColors[random.nextInt(ConfettiColors.size)],
            )
        }
    }
    LaunchedEffect(impact) {
        if (impact > 0) {
            time.snapTo(0f)
            time.animateTo(CONFETTI_SECONDS, tween((CONFETTI_SECONDS * 1000).toInt(), easing = LinearEasing))
        }
    }

    Canvas(modifier = modifier) {
        val t = time.value
        if (impact == 0 || t >= CONFETTI_SECONDS) return@Canvas
        val origin = Offset(center.x, center.y - FrameGap.toPx() / 2f)
        pieces.forEach { p ->
            val local = t - p.delay
            if (local <= 0f) return@forEach
            val fade = 1f - smoothstep(0.6f * CONFETTI_SECONDS, CONFETTI_SECONDS, local)
            val x = origin.x + (p.x0 + p.vx * local + sin(local * 3f + p.sway) * 14f).dp.toPx()
            val y = origin.y + (p.y0 + p.vy * local + 0.5f * CONFETTI_GRAVITY * local * local).dp.toPx()
            val flap = abs(cos(local * p.flutter))
            rotate(degrees = p.angle + p.spin * local, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = fade),
                    topLeft = Offset(x - p.width.dp.toPx() / 2f, y - p.height.dp.toPx() * flap / 2f),
                    size = Size(p.width.dp.toPx(), p.height.dp.toPx() * flap),
                )
            }
        }
    }
}
