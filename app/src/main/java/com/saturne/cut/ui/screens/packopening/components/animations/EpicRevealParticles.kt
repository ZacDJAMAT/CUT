package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.random.Random

// Données générées une fois (graine fixe pour un rendu stable)

internal class Bokeh(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val drift: Float,
    val color: Color,
)

internal class Sparkle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val frequency: Float,
    val drift: Float,
    val color: Color,
)

internal class Streak(
    val angle: Float,
    val length: Float,
    val width: Float,
    val delay: Float,
    val speed: Float,
)

internal fun generateBokeh(tint: RevealTint): List<Bokeh> {
    val random = Random(11)
    return List(22) {
        Bokeh(
            x = random.nextFloat() - 0.5f,
            y = random.nextFloat() - 0.5f,
            radius = 16f + random.nextFloat() * 36f,
            phase = random.nextFloat(),
            drift = 8f + random.nextFloat() * 24f,
            color = tint.iridescent[random.nextInt(tint.iridescent.size)],
        )
    }
}

internal fun generateSparkles(tint: RevealTint): List<Sparkle> {
    val random = Random(7)
    return List(42) {
        Sparkle(
            x = random.nextFloat() - 0.5f,
            y = random.nextFloat() - 0.5f,
            radius = 4f + random.nextFloat() * 9f,
            phase = random.nextFloat(),
            frequency = 1.5f + random.nextFloat() * 2f,
            drift = 10f + random.nextFloat() * 30f,
            color = tint.sparkles[random.nextInt(tint.sparkles.size)],
        )
    }
}

internal fun generateStreaks(): List<Streak> {
    val random = Random(23)
    return List(36) {
        Streak(
            angle = random.nextFloat() * 360f,
            length = 14f + random.nextFloat() * 26f,
            width = 1.5f + random.nextFloat() * 1.5f,
            delay = random.nextFloat() * 0.14f,
            speed = 0.7f + random.nextFloat() * 0.6f,
        )
    }
}

/** Étoile à 4 branches avec halo coloré, façon scintillement TCG Pocket. */
internal fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color, alpha: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            0f to color,
            1f to Color.Transparent,
            center = center,
            radius = radius * 0.6f,
        ),
        radius = radius * 0.6f,
        center = center,
        alpha = alpha * 0.7f,
    )
    val strokeWidth = (radius * 0.08f).coerceIn(1.dp.toPx(), 3.dp.toPx())
    listOf(Offset(radius, 0f), Offset(0f, radius)).forEach { arm ->
        drawLine(
            brush = Brush.linearGradient(
                0f to Color.Transparent,
                0.5f to Color.White,
                1f to Color.Transparent,
                start = center - arm,
                end = center + arm,
            ),
            start = center - arm,
            end = center + arm,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round,
            alpha = alpha,
        )
    }
    drawCircle(color = Color.White, radius = radius * 0.12f, center = center, alpha = alpha)
}
