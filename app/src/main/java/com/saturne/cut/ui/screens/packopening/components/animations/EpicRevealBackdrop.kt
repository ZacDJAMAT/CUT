package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Fond plein écran centré sur la carte (voir [EPIC_REVEAL_DURATION_MS] pour la chronologie) : ambiance violette,
 * lueurs diffuses, bokeh, étoiles, halo, traînées et lens flare. Dessine volontairement au-delà de ses bornes pour
 * couvrir tout l'écran.
 */
@Composable
fun EpicRevealBackdrop(
    progress: Float,
    modifier: Modifier = Modifier,
    tint: RevealTint = EpicTint,
) {
    val bokeh = remember(tint) { generateBokeh(tint) }
    val sparkles = remember(tint) { generateSparkles(tint) }
    val streaks = remember { generateStreaks() }

    Canvas(modifier = modifier) {
        val cardSize = Size(CardDimensions.Width.toPx(), CardDimensions.Height.toPx())
        val reach = size.maxDimension * 2.5f

        drawHaze(progress, reach, tint)
        drawBokeh(progress, bokeh)
        drawCardGlow(progress, cardSize, tint)
        drawSparkles(progress, sparkles)
        drawHalo(progress, cardSize, tint)
        drawStreaks(progress, streaks, cardSize)
        drawFlare(progress, cardSize)
    }
}

private val VIGNETTE_STOPS = smoothStops(
    from = 0.2f,
    to = 1f,
    startColor = Color.Black.copy(alpha = 0f),
    endColor = Color.Black.copy(alpha = 0.75f),
)

private fun DrawScope.drawHaze(progress: Float, reach: Float, tint: RevealTint) {
    val alpha = smoothstep(0f, 0.08f, progress) * (1f - smoothstep(0.82f, 1f, progress))
    if (alpha <= 0f) return
    val topLeft = center - Offset(reach, reach)
    val area = Size(reach * 2f, reach * 2f)

    drawRect(
        brush = Brush.radialGradient(*tint.hazeStops, center = center, radius = 520.dp.toPx()),
        topLeft = topLeft,
        size = area,
        alpha = alpha * 0.97f,
    )
    // Vignettage cinéma : les bords s'enfoncent dans le noir
    drawRect(
        brush = Brush.radialGradient(*VIGNETTE_STOPS, center = center, radius = size.maxDimension * 0.75f),
        topLeft = topLeft,
        size = area,
        alpha = alpha,
    )
}

/** Cercles flous flottant lentement dans le fond, comme une profondeur de champ d'objectif. */
private fun DrawScope.drawBokeh(progress: Float, bokeh: List<Bokeh>) {
    val alpha = smoothstep(0.03f, 0.16f, progress) * (1f - smoothstep(0.7f, 0.9f, progress))
    if (alpha <= 0f) return

    bokeh.forEach { b ->
        val radius = b.radius.dp.toPx()
        val position = Offset(
            x = center.x + b.x * size.width * 1.2f,
            y = center.y + b.y * size.height * 1.6f - progress * b.drift.dp.toPx(),
        )
        val breathe = 0.65f + 0.35f * sin(2f * PI.toFloat() * (progress * 1.5f + b.phase))
        drawCircle(
            brush = Brush.radialGradient(
                0f to b.color.copy(alpha = 0.55f),
                0.75f to b.color.copy(alpha = 0.35f),
                1f to Color.Transparent,
                center = position,
                radius = radius,
            ),
            radius = radius,
            center = position,
            alpha = alpha * breathe * 0.4f,
        )
    }
}

/**
 * Lueur diffuse qui émane de la carte : bloom violet, halos chromatiques doux,
 * onde de choc floue et traînée anamorphique horizontale.
 */
private fun DrawScope.drawCardGlow(progress: Float, cardSize: Size, tint: RevealTint) {
    val alpha = smoothstep(0.02f, 0.1f, progress) * (1f - smoothstep(0.24f, 0.38f, progress))
    if (alpha <= 0f) return
    drawBloom(alpha, tint)
    drawChromaticHalos(progress, alpha, cardSize, tint)
    drawShockRing(progress, alpha, tint)
    drawAnamorphicStreak(alpha, tint)
}

/** Bloom violet derrière la carte. */
private fun DrawScope.drawBloom(alpha: Float, tint: RevealTint) {
    val radius = 300.dp.toPx()
    drawCircle(
        brush = Brush.radialGradient(
            0f to tint.bloomCore,
            0.5f to tint.bloomOuter.copy(alpha = 0.45f),
            1f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
        alpha = alpha * 0.55f,
    )
}

/** Halos chromatiques concentriques épousant la forme de la carte. */
private fun DrawScope.drawChromaticHalos(progress: Float, alpha: Float, cardSize: Size, tint: RevealTint) {
    val pulse = 1f + 0.1f * sin(progress * 14f)
    // Beaucoup de couches très fines et à chute quadratique : aucune marche visible entre elles
    val layers = 56
    for (k in 0 until layers) {
        val fraction = k / layers.toFloat()
        val inflate = (6f + k * 2.5f).dp.toPx() * pulse
        // Les couleurs glissent en continu au lieu de changer par paliers
        val color = lerp(
            tint.iridescent[(k / 8) % tint.iridescent.size],
            tint.iridescent[(k / 8 + 1) % tint.iridescent.size],
            (k % 8) / 8f,
        )
        drawInflatedCard(cardSize, inflate, color, alpha * 0.03f * (1f - fraction) * (1f - fraction))
    }
}

/** Onde de choc douce. */
private fun DrawScope.drawShockRing(progress: Float, alpha: Float, tint: RevealTint) {
    val ringT = ((progress - 0.04f) / 0.3f).coerceIn(0f, 1f)
    if (ringT !in 0.001f..0.999f) return
    val ringRadius = 60.dp.toPx() + easeOutCubic(ringT) * size.maxDimension * 0.55f
    val ringWidth = 70.dp.toPx()
    val outer = ringRadius + ringWidth
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color.Transparent,
            ((ringRadius - ringWidth) / outer).coerceAtLeast(0f) to Color.Transparent,
            ringRadius / outer to tint.ring,
            1f to Color.Transparent,
            center = center,
            radius = outer,
        ),
        radius = outer,
        center = center,
        alpha = alpha * (1f - ringT) * 0.5f,
    )
}

/** Traînée anamorphique horizontale : une large bande diffuse et un fil lumineux. */
private fun DrawScope.drawAnamorphicStreak(alpha: Float, tint: RevealTint) {
    val streakWidth = size.width * 1.8f
    val brush = Brush.horizontalGradient(
        0f to Color.Transparent,
        0.5f to tint.streak,
        1f to Color.Transparent,
        startX = center.x - streakWidth / 2f,
        endX = center.x + streakWidth / 2f,
    )
    drawRect(
        brush = brush,
        topLeft = Offset(center.x - streakWidth / 2f, center.y - 30.dp.toPx()),
        size = Size(streakWidth, 60.dp.toPx()),
        alpha = alpha * 0.12f,
    )
    drawRect(
        brush = brush,
        topLeft = Offset(center.x - streakWidth / 2f, center.y - 1.5.dp.toPx()),
        size = Size(streakWidth, 3.dp.toPx()),
        alpha = alpha * 0.6f,
    )
}

private fun DrawScope.drawSparkles(progress: Float, sparkles: List<Sparkle>) {
    val globalAlpha = smoothstep(0.16f, 0.28f, progress) * (1f - smoothstep(0.82f, 0.98f, progress))
    if (globalAlpha <= 0f) return

    sparkles.forEach { s ->
        val twinkle = 0.5f + 0.5f * sin(2f * PI.toFloat() * (progress * s.frequency + s.phase))
        val alpha = globalAlpha * twinkle
        if (alpha < 0.02f) return@forEach
        val position = Offset(
            x = center.x + s.x * size.width * 1.1f,
            y = center.y + s.y * size.height * 2f - progress * s.drift.dp.toPx(),
        )
        drawSparkle(
            center = position,
            radius = s.radius.dp.toPx() * (0.6f + 0.4f * twinkle),
            color = s.color,
            alpha = alpha,
        )
    }
}

private fun DrawScope.drawHalo(progress: Float, cardSize: Size, tint: RevealTint) {
    val halo = haloIntensity(progress)
    if (halo <= 0f) return
    val layers = 40
    for (k in 0 until layers) {
        val fraction = k / layers.toFloat()
        drawInflatedCard(
            cardSize = cardSize,
            inflate = k * 1.05.dp.toPx(),
            color = lerp(tint.flash, tint.halo, fraction),
            alpha = halo * 0.2f * (1f - fraction).pow(2),
        )
    }
}

/** Contour de la carte (centrée) agrandi de [inflate] de chaque côté. */
private fun DrawScope.drawInflatedCard(cardSize: Size, inflate: Float, color: Color, alpha: Float) {
    val corner = CardDimensions.Corner.toPx()
    val topLeft = center - Offset(cardSize.width / 2f, cardSize.height / 2f)
    drawRoundRect(
        color = color,
        topLeft = topLeft - Offset(inflate, inflate),
        size = Size(cardSize.width + inflate * 2f, cardSize.height + inflate * 2f),
        cornerRadius = CornerRadius(corner + inflate, corner + inflate),
        alpha = alpha,
    )
}

private fun DrawScope.drawStreaks(progress: Float, streaks: List<Streak>, cardSize: Size) {
    streaks.forEach { s ->
        val t = ((progress - BURST_START - s.delay) / 0.2f).coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) return@forEach

        val angle = Math.toRadians(s.angle.toDouble())
        val dir = Offset(cos(angle).toFloat(), sin(angle).toFloat())
        // Distance du centre au bord de la carte dans cette direction
        val edge = min(
            cardSize.width / 2f / abs(dir.x).coerceAtLeast(0.001f),
            cardSize.height / 2f / abs(dir.y).coerceAtLeast(0.001f),
        )
        val travel = easeOutCubic(t) * 170.dp.toPx() * s.speed
        val start = center + dir * (edge + 6.dp.toPx() + travel)
        val end = start + dir * (s.length.dp.toPx() * (1f - t * 0.4f))
        drawLine(
            brush = Brush.linearGradient(0f to Color.White.copy(alpha = 0.2f), 1f to Color.White, start = start, end = end),
            start = start,
            end = end,
            strokeWidth = s.width.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = smoothstep(0f, 0.1f, t) * (1f - t),
        )
    }
}

private fun DrawScope.drawFlare(progress: Float, cardSize: Size) {
    val flare = bump(0.58f, 0.62f, 0.74f, progress)
    if (flare <= 0f) return

    val position = center + Offset(cardSize.width * 0.5f, -cardSize.height * 0.36f)
    val radius = 110.dp.toPx()
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color.White,
            0.3f to Color.White.copy(alpha = 0.5f),
            1f to Color.Transparent,
            center = position,
            radius = radius,
        ),
        radius = radius,
        center = position,
        alpha = flare,
    )
    drawSparkle(center = position, radius = 150.dp.toPx(), color = Color.White, alpha = flare)
}
