package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Révélation d'une carte ÉPIQUE, calquée sur la séquence de Pokémon TCG Pocket :
 * 1. Lueurs violettes diffuses qui émanent de la carte (bloom, onde de choc, traînée anamorphique),
 *    sur un fond sombre vignetté avec bokeh. La carte grossit légèrement.
 * 2. Les lueurs se dissipent, laissant des étoiles scintillantes.
 * 3. La carte fait un tour complet sur elle-même (on aperçoit son dos).
 * 4. Un reflet blanc balaie la carte, puis un halo éclate autour avec traînées et lens flare.
 * 5. Tout se dissipe progressivement.
 *
 * Toute la chronologie est pilotée par un unique `progress` linéaire de 0 à 1.
 */
const val EPIC_REVEAL_DURATION_MS = 2400

private val CARD_WIDTH = 240.dp
private val CARD_HEIGHT = 436.dp
private val CARD_CORNER = 12.dp

/** Tour complet de la carte sur l'axe Y (en degrés). */
fun epicRevealRotationY(progress: Float): Float {
    val t = ((progress - 0.25f) / 0.21f).coerceIn(0f, 1f)
    return 360f * easeInOutCubic(t)
}

/** Léger zoom pendant l'explosion de rayons, résorbé pendant la rotation. */
fun epicRevealScale(progress: Float): Float =
    1f + 0.05f * smoothstep(0.04f, 0.2f, progress) * (1f - smoothstep(0.3f, 0.46f, progress))

/** Vrai lorsque la rotation présente le dos de la carte au spectateur. */
fun epicRevealShowsBack(progress: Float): Boolean {
    val angle = epicRevealRotationY(progress) % 360f
    return angle > 90f && angle < 270f
}

/**
 * Fond plein écran centré sur la carte : ambiance violette, lueurs diffuses, bokeh, étoiles, halo, traînées et lens flare.
 * Dessine volontairement au-delà de ses bornes pour couvrir tout l'écran.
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
        val cardSize = Size(CARD_WIDTH.toPx(), CARD_HEIGHT.toPx())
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
    Canvas(modifier = modifier.requiredSize(width = CARD_WIDTH, height = CARD_HEIGHT)) {
        val corner = CARD_CORNER.toPx()
        val clip = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, corner, corner))
        }

        val wash = bump(0.47f, 0.56f, 0.68f, progress)
        val sweepT = ((progress - 0.46f) / 0.18f).coerceIn(0f, 1f)
        val edgeGlow = haloIntensity(progress)

        clipPath(clip) {
            if (wash > 0f) {
                drawRect(color = tint.flash, alpha = wash * 0.6f)
            }

            // Balayage diagonal haut-gauche -> bas-droite
            if (sweepT > 0f && sweepT < 1f) {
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

            if (edgeGlow > 0f) {
                drawRoundRect(
                    color = tint.flash,
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = 4.dp.toPx()),
                    alpha = edgeGlow * 0.9f,
                )
            }
        }

        val glint = bump(0.58f, 0.63f, 0.72f, progress)
        if (glint > 0f) {
            drawSparkle(
                center = Offset(size.width * 0.5f, 0f),
                radius = 34.dp.toPx() * glint,
                color = Color.White,
                alpha = glint,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Chronologie
// ---------------------------------------------------------------------------

private fun haloIntensity(progress: Float): Float =
    smoothstep(0.58f, 0.63f, progress) * (1f - smoothstep(0.7f, 0.92f, progress))

private const val BURST_START = 0.6f

// ---------------------------------------------------------------------------
// Couches du fond
// ---------------------------------------------------------------------------

/** Dégradés échantillonnés finement avec une courbe douce, pour éviter les bandes visibles. */
private fun smoothStops(
    from: Float,
    to: Float,
    startColor: Color,
    endColor: Color,
    steps: Int = 24,
): Array<Pair<Float, Color>> = Array(steps + 1) { i ->
    val t = i / steps.toFloat()
    (from + (to - from) * t) to lerp(startColor, endColor, smoothstep(0f, 1f, t))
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

    drawRect(
        brush = Brush.radialGradient(
            *tint.hazeStops,
            center = center,
            radius = 520.dp.toPx(),
        ),
        topLeft = center - Offset(reach, reach),
        size = Size(reach * 2f, reach * 2f),
        alpha = alpha * 0.97f,
    )

    // Vignettage cinéma : les bords s'enfoncent dans le noir
    drawRect(
        brush = Brush.radialGradient(
            *VIGNETTE_STOPS,
            center = center,
            radius = size.maxDimension * 0.75f,
        ),
        topLeft = center - Offset(reach, reach),
        size = Size(reach * 2f, reach * 2f),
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

    // Bloom violet derrière la carte
    drawCircle(
        brush = Brush.radialGradient(
            0f to tint.bloomCore,
            0.5f to tint.bloomOuter.copy(alpha = 0.45f),
            1f to Color.Transparent,
            center = center,
            radius = 300.dp.toPx(),
        ),
        radius = 300.dp.toPx(),
        center = center,
        alpha = alpha * 0.55f,
    )

    // Halos chromatiques concentriques épousant la forme de la carte
    val corner = CARD_CORNER.toPx()
    val topLeft = center - Offset(cardSize.width / 2f, cardSize.height / 2f)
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
        drawRoundRect(
            color = color,
            topLeft = topLeft - Offset(inflate, inflate),
            size = Size(cardSize.width + inflate * 2f, cardSize.height + inflate * 2f),
            cornerRadius = CornerRadius(corner + inflate, corner + inflate),
            alpha = alpha * 0.03f * (1f - fraction) * (1f - fraction),
        )
    }

    // Onde de choc douce
    val ringT = ((progress - 0.04f) / 0.3f).coerceIn(0f, 1f)
    if (ringT in 0.001f..0.999f) {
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

    // Traînée anamorphique horizontale
    val streakWidth = size.width * 1.8f
    val streakBrush = Brush.horizontalGradient(
        0f to Color.Transparent,
        0.5f to tint.streak,
        1f to Color.Transparent,
        startX = center.x - streakWidth / 2f,
        endX = center.x + streakWidth / 2f,
    )
    drawRect(
        brush = streakBrush,
        topLeft = Offset(center.x - streakWidth / 2f, center.y - 30.dp.toPx()),
        size = Size(streakWidth, 60.dp.toPx()),
        alpha = alpha * 0.12f,
    )
    drawRect(
        brush = streakBrush,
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

    val corner = CARD_CORNER.toPx()
    val topLeft = center - Offset(cardSize.width / 2f, cardSize.height / 2f)
    val layers = 40
    for (k in 0 until layers) {
        val inflate = k * 1.05.dp.toPx()
        val fraction = k / layers.toFloat()
        drawRoundRect(
            color = lerp(tint.flash, tint.halo, fraction),
            topLeft = topLeft - Offset(inflate, inflate),
            size = Size(cardSize.width + inflate * 2f, cardSize.height + inflate * 2f),
            cornerRadius = CornerRadius(corner + inflate, corner + inflate),
            alpha = halo * 0.2f * (1f - fraction).pow(2),
        )
    }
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
        val alpha = smoothstep(0f, 0.1f, t) * (1f - t)

        drawLine(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.2f),
                1f to Color.White,
                start = start,
                end = end,
            ),
            start = start,
            end = end,
            strokeWidth = s.width.dp.toPx(),
            cap = StrokeCap.Round,
            alpha = alpha,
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

/** Étoile à 4 branches avec halo coloré, façon scintillement TCG Pocket. */
private fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color, alpha: Float) {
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

// ---------------------------------------------------------------------------
// Données générées une fois (graine fixe pour un rendu stable)
// ---------------------------------------------------------------------------

private data class Bokeh(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val drift: Float,
    val color: Color,
)

private data class Sparkle(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float,
    val frequency: Float,
    val drift: Float,
    val color: Color,
)

private data class Streak(
    val angle: Float,
    val length: Float,
    val width: Float,
    val delay: Float,
    val speed: Float,
)

/** Palette d'une révélation : violette pour l'épique, dorée pour la légendaire. */
class RevealTint(
    hazeInner: Color,
    hazeOuter: Color,
    val bloomCore: Color,
    val bloomOuter: Color,
    val ring: Color,
    val streak: Color,
    val halo: Color,
    val flash: Color,
    val iridescent: List<Color>,
    val sparkles: List<Color>,
) {
    internal val hazeStops = smoothStops(0f, 1f, hazeInner, hazeOuter)
}

val EpicTint = RevealTint(
    hazeInner = Color(0xFF3A1D68),
    hazeOuter = Color(0xFF070312),
    bloomCore = Color(0xFF8C5CD6),
    bloomOuter = Color(0xFF5E32A8),
    ring = Color(0xFFB88CFF),
    streak = Color(0xFFD2B4FF),
    halo = Color(0xFFE8D8FF),
    flash = Color.White,
    iridescent = listOf(
        Color(0xFFD27CFF), Color(0xFFFF8FD8), Color(0xFF8C9CFF),
        Color(0xFFB08CFF), Color(0xFF7FD0FF), Color(0xFFE2C8FF),
    ),
    sparkles = listOf(Color.White, Color(0xFFFFC4F0), Color(0xFFC4F0FF), Color(0xFFFFF1B8)),
)

val LegendaryTint = RevealTint(
    hazeInner = Color(0xFF5C3B07),
    hazeOuter = Color(0xFF0E0802),
    bloomCore = Color(0xFFFFC94D),
    bloomOuter = Color(0xFFB8860B),
    ring = Color(0xFFFFD97A),
    streak = Color(0xFFFFE9A8),
    halo = Color(0xFFFFE08A),
    flash = Color(0xFFFFF6D6),
    iridescent = listOf(
        Color(0xFFFFC94D), Color(0xFFFFA726), Color(0xFFFFE082),
        Color(0xFFE6A800), Color(0xFFFFD54F), Color(0xFFFFF1B8),
    ),
    sparkles = listOf(Color.White, Color(0xFFFFE08A), Color(0xFFFFF1B8), Color(0xFFFFC94D)),
)

private fun generateBokeh(tint: RevealTint): List<Bokeh> {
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

private fun generateSparkles(tint: RevealTint): List<Sparkle> {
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

private fun generateStreaks(): List<Streak> {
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

// ---------------------------------------------------------------------------
// Outils
// ---------------------------------------------------------------------------

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Monte de 0 à 1 entre [start] et [peak], redescend à 0 en [end]. */
private fun bump(start: Float, peak: Float, end: Float, x: Float): Float =
    smoothstep(start, peak, x) * (1f - smoothstep(peak, end, x))

private fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

private fun lerpFloat(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction
