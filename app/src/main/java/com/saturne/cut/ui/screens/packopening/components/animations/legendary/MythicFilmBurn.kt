package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Durée de la combustion de la pellicule mythique, du premier feu au dernier cadre consumé. */
const val MYTHIC_BURN_MS = 5400

private const val RIM_STEPS = 120
private const val FIRE_PARTICLES = 320
private const val EMBER_COUNT = 90

private val CharColor = Color(0xFF0B0504)
private val ScorchColor = Color(0xFF6B1606)
private val GlowDeepRed = Color(0xFF8E1206)
private val GlowRed = Color(0xFFD42A0A)
private val GlowOrange = Color(0xFFFF6A1A)
private val GlowYellow = Color(0xFFFFB347)
private val EmberColor = Color(0xFFFF7A22)

/** Particule de feu : naît sur le front, monte en rétrécissant et en passant de l'orange au rouge sombre. */
private class FireSeed(
    val angle: Float,
    val phase: Float,
    val rate: Float,
    /** Rayon de départ et hauteur de montée, en dp. */
    val size: Float,
    val rise: Float,
    val sway: Float,
    /** Décalage radial relatif : certaines particules naissent un peu en arrière du front, dans la zone incandescente. */
    val inset: Float,
)

private class EmberSeed(
    val angle: Float,
    val phase: Float,
    val rate: Float,
    val drift: Float,
    val size: Float,
)

private val fireSeeds = Random(11).let { random ->
    List(FIRE_PARTICLES) {
        FireSeed(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            phase = random.nextFloat(),
            rate = 0.35f + random.nextFloat() * 0.55f,
            size = 9f + random.nextFloat() * 17f,
            rise = 35f + random.nextFloat() * 80f,
            sway = (random.nextFloat() - 0.5f) * 36f,
            inset = random.nextFloat() * 0.07f,
        )
    }
}

private val emberSeeds = Random(23).let { random ->
    List(EMBER_COUNT) {
        EmberSeed(
            angle = random.nextFloat() * 2f * PI.toFloat(),
            phase = random.nextFloat(),
            rate = 0.25f + random.nextFloat() * 0.5f,
            drift = (random.nextFloat() - 0.5f) * 70f,
            size = 1.2f + random.nextFloat() * 2.2f,
        )
    }
}

/** Contour irrégulier du front de feu (rayon relatif, entre 0,68 et 1,32), qui frémit légèrement avec le temps. */
private fun rimRadius(theta: Float, time: Float): Float =
    1f + 0.16f * sin(3f * theta + 1.3f) + 0.10f * sin(7f * theta + 0.4f) +
        0.06f * sin(13f * theta + 2.1f + time * 1.2f) + 0.03f * sin(21f * theta + time * 4f)

private fun rimPath(center: Offset, radius: Float, time: Float): Path = Path().apply {
    for (i in 0..RIM_STEPS) {
        val theta = i * 2f * PI.toFloat() / RIM_STEPS
        val r = radius * rimRadius(theta, time)
        val x = center.x + cos(theta) * r
        val y = center.y + sin(theta) * r
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** Couleur d'une particule selon son âge (0 = naissance) : un peu d'orange vif au départ, puis surtout du rouge, de plus en plus sombre. */
private fun fireColor(life: Float): Color = when {
    life < 0.12f -> lerpColor(GlowYellow, GlowOrange, life / 0.12f)
    life < 0.4f -> lerpColor(GlowOrange, GlowRed, (life - 0.12f) / 0.28f)
    else -> lerpColor(GlowRed, GlowDeepRed, (life - 0.4f) / 0.6f)
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
)

/**
 * Dessine, par-dessus la pellicule, un feu qui démarre au milieu et la consume lentement jusqu'aux bords : bord roussi puis
 * carbonisé, trou rendu transparent (le calque doit être composé hors-écran), large zone incandescente rouge, particules de feu
 * qui montent et braises. [progress] va de 0 (intacte) à 1 (entièrement consumée), [time] est en secondes et ne sert qu'au vacillement.
 */
fun DrawScope.drawMythicBurn(progress: Float, time: Float) {
    if (progress <= 0f) return
    val center = Offset(size.width / 2f, size.height / 2f)
    // 0,68 est le rayon relatif minimal du contour : à progress = 1 même les coins sont consumés
    val maxRadius = hypot(size.width, size.height) / 2f * 1.5f
    val radius = maxRadius * progress.pow(1.1f)
    val dp = density
    val flicker = 0.8f + 0.2f * sin(time * 11f) * sin(time * 5.3f + 1f)

    // Pellicule qui roussit, puis noircit, puis le trou
    drawPath(rimPath(center, radius * 1.34f, time), ScorchColor.copy(alpha = 0.4f))
    drawPath(rimPath(center, radius * 1.20f, time), ScorchColor.copy(alpha = 0.7f))
    drawPath(rimPath(center, radius * 1.10f, time), CharColor)
    drawPath(rimPath(center, radius, time), Color.Black, blendMode = BlendMode.Clear)

    // Zone incandescente : de larges bandes rouges qui s'éclaircissent vers l'orange sur le bord du trou
    fun glow(scale: Float, width: Float, color: Color, alpha: Float) = drawPath(
        rimPath(center, radius * scale, time),
        color.copy(alpha = alpha * flicker),
        style = Stroke(width = width * dp, join = StrokeJoin.Round),
    )
    glow(1.07f, 34f, GlowDeepRed, 0.55f)
    glow(1.045f, 20f, GlowRed, 0.75f)
    glow(1.025f, 9f, GlowOrange, 0.8f)
    glow(1.01f, 3f, GlowYellow, 0.55f)

    // Les flammes s'épanouissent à l'allumage et retombent quand tout est consumé
    val bloom = (radius / (36f * dp)).coerceIn(0f, 1f)
    val fade = 1f - ((progress - 0.9f) / 0.1f).coerceIn(0f, 1f)
    val strength = bloom * fade
    if (strength <= 0f) return

    for (seed in fireSeeds) {
        val life = (time * seed.rate + seed.phase) % 1f
        val rim = radius * rimRadius(seed.angle, time) * (1.02f - seed.inset)
        val x = center.x + cos(seed.angle) * rim + sin(life * 7f + seed.phase * 9f) * seed.sway * dp * life
        val y = center.y + sin(seed.angle) * rim - life * seed.rise * dp
        val r = seed.size * dp * (1f - 0.65f * life) * strength
        if (r < 1f) continue
        val color = fireColor(life)
        val alpha = (1f - life).pow(0.7f) * 0.7f
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = alpha),
                0.55f to color.copy(alpha = alpha * 0.45f),
                1f to Color.Transparent,
                center = Offset(x, y),
                radius = r,
            ),
            radius = r,
            center = Offset(x, y),
            blendMode = BlendMode.Plus,
        )
    }

    // Braises qui s'envolent du front de feu
    for (seed in emberSeeds) {
        val life = (time * seed.rate + seed.phase) % 1f
        val rim = radius * rimRadius(seed.angle, time)
        val x = center.x + cos(seed.angle) * rim + seed.drift * dp * life + sin(life * 9f + seed.phase * 6f) * 6f * dp
        val y = center.y + sin(seed.angle) * rim - life * 170f * dp
        drawCircle(EmberColor.copy(alpha = (1f - life) * strength), radius = seed.size * dp * (1f - life * 0.5f), center = Offset(x, y))
    }
}
