package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/** Durée de la combustion de la pellicule mythique, du premier feu au dernier cadre consumé. */
const val MYTHIC_BURN_MS = 4700

private const val RIM_STEPS = 120

/** Gravité des cendres en dp/s² : elles montent d'abord avec l'air chaud, puis retombent. */
private const val ASH_GRAVITY = 85f

private val CharColor = Color(0xFF0B0504)
private val ScorchColor = Color(0xFF6B1606)
private val GlowDeepRed = Color(0xFF8E1206)
private val GlowRed = Color(0xFFD42A0A)
private val GlowOrange = Color(0xFFFF6A1A)
private val GlowYellow = Color(0xFFFFB347)
private val EmberColor = Color(0xFFFF7A22)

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
    // 0,65 est le rayon relatif minimal du contour : à progress = 1 tout l'écran visible (80 % au plus de la pellicule
    // débordante) est consumé, donc aucun temps mort entre la fin du feu et la suite
    val maxRadius = hypot(size.width, size.height) / 2f * 1.3f
    val radius = maxRadius * progress.pow(1.1f)

    drawBurntHole(center, radius, time)
    drawIncandescentRim(center, radius, time)

    // Les flammes s'épanouissent à l'allumage et retombent quand tout est consumé
    val bloom = (radius / (36f * density)).coerceIn(0f, 1f)
    val fade = 1f - ((progress - 0.9f) / 0.1f).coerceIn(0f, 1f)
    val strength = bloom * fade
    if (strength <= 0f) return

    drawFlames(center, radius, time, strength)
    drawEmbers(center, radius, time, strength)
    // Cendres et morceaux de pellicule carbonisée : nés sur le front, ils laissent une traînée derrière lui
    for (seed in ashSeeds) drawAshPiece(seed, center, maxRadius, progress, time, fade)
}

/** Pellicule qui roussit, puis noircit, puis le trou. */
private fun DrawScope.drawBurntHole(center: Offset, radius: Float, time: Float) {
    drawPath(rimPath(center, radius * 1.34f, time), ScorchColor.copy(alpha = 0.4f))
    drawPath(rimPath(center, radius * 1.20f, time), ScorchColor.copy(alpha = 0.7f))
    drawPath(rimPath(center, radius * 1.10f, time), CharColor)
    drawPath(rimPath(center, radius, time), Color.Black, blendMode = BlendMode.Clear)
}

/** Zone incandescente : de larges bandes rouges qui s'éclaircissent vers l'orange sur le bord du trou. */
private fun DrawScope.drawIncandescentRim(center: Offset, radius: Float, time: Float) {
    val flicker = 0.8f + 0.2f * sin(time * 11f) * sin(time * 5.3f + 1f)
    fun glow(scale: Float, width: Float, color: Color, alpha: Float) = drawPath(
        rimPath(center, radius * scale, time),
        color.copy(alpha = alpha * flicker),
        style = Stroke(width = width * density, join = StrokeJoin.Round),
    )
    glow(1.07f, 34f, GlowDeepRed, 0.55f)
    glow(1.045f, 20f, GlowRed, 0.75f)
    glow(1.025f, 9f, GlowOrange, 0.8f)
    glow(1.01f, 3f, GlowYellow, 0.55f)
}

/** Particules de feu qui naissent sur le front et montent en rétrécissant. */
private fun DrawScope.drawFlames(center: Offset, radius: Float, time: Float, strength: Float) {
    val dp = density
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
}

/** Braises qui s'envolent du front de feu. */
private fun DrawScope.drawEmbers(center: Offset, radius: Float, time: Float, strength: Float) {
    val dp = density
    for (seed in emberSeeds) {
        val life = (time * seed.rate + seed.phase) % 1f
        val rim = radius * rimRadius(seed.angle, time)
        val x = center.x + cos(seed.angle) * rim + seed.drift * dp * life + sin(life * 9f + seed.phase * 6f) * 6f * dp
        val y = center.y + sin(seed.angle) * rim - life * 170f * dp
        drawCircle(EmberColor.copy(alpha = (1f - life) * strength), radius = seed.size * dp * (1f - life * 0.5f), center = Offset(x, y))
    }
}

/**
 * Une cendre : sa position de naissance est celle du front de feu au moment où elle s'est détachée (donc le front qui avance
 * en sème derrière lui), puis elle monte avec l'air chaud, retombe et s'éteint. Dessinée comme les étincelles de la vidéo :
 * fine traînée orientée dans le sens du déplacement (flou de mouvement), couleur selon sa classe de luminosité, scintillement.
 */
private fun DrawScope.drawAshPiece(seed: AshSeed, center: Offset, maxRadius: Float, progress: Float, time: Float, fade: Float) {
    val life = (time * seed.rate + seed.phase) % 1f
    val age = life / seed.rate
    val bornProgress = progress - age / (MYTHIC_BURN_MS / 1000f)
    if (bornProgress <= 0f) return
    val dp = density
    val rim = maxRadius * bornProgress.pow(1.1f) * rimRadius(seed.angle, time - age) * 0.97f
    val x = center.x + cos(seed.angle) * rim + (seed.drift * age + sin(age * 3f + seed.phase * 9f) * 8f) * dp
    val y = center.y + sin(seed.angle) * rim + (-seed.rise * age + 0.5f * ASH_GRAVITY * age * age) * dp

    // Vitesse en px/s (dérivée de la position par rapport à l'âge) : la traînée suit le mouvement, vers le haut puis vers le bas
    val vx = (seed.drift + cos(age * 3f + seed.phase * 9f) * 24f) * dp
    val vy = (-seed.rise + ASH_GRAVITY * age) * dp
    val speed = hypot(vx, vy)
    val dirX = if (speed > 1f) vx / speed else 0f
    val dirY = if (speed > 1f) vy / speed else -1f

    val look = sparkLookOf(seed)
    val sizeFactor = if (seed.scrap) 1.35f else 0.75f + (seed.size - 1.6f) / 3f * 0.5f
    val unit = SPARK_DP_PER_VIDEO_PX * dp * sizeFactor
    val width = look.widthPx * unit
    val length = maxOf(look.lengthPx * unit * (0.85f + 0.3f * seed.aspect), minOf(speed * SPARK_TRAIL_SECONDS, SPARK_MAX_LENGTH_DP * dp))

    // Scintillement irrégulier (d'une image à l'autre la luminosité varie de -30 % à +50 % dans la vidéo)
    val flicker = (0.75f + 0.25f * sin(time * (38f + seed.spin * 0.03f) + seed.phase * 60f) + 0.15f * sin(time * 17f + seed.phase * 23f))
        .coerceIn(0.35f, 1.15f)
    val alpha = ((1f - life).pow(0.6f) * fade * flicker).coerceIn(0f, 1f)

    drawSpark(look, head = Offset(x, y), dirX = dirX, dirY = dirY, length = length, width = width, alpha = alpha)
}

/** Classe de luminosité d'une cendre : les morceaux de pellicule sont toujours les plus vifs. */
private fun sparkLookOf(seed: AshSeed): SparkLook = when {
    seed.scrap || seed.tone >= 0.92f -> SparkHot
    seed.tone >= 0.80f -> SparkOrange
    seed.tone >= 0.55f -> SparkRed
    else -> SparkDim
}

/** Traînée orientée vers [head] ; les plus vives ont un cœur jaune-orangé plus fin vers la tête, et un léger halo. */
private fun DrawScope.drawSpark(look: SparkLook, head: Offset, dirX: Float, dirY: Float, length: Float, width: Float, alpha: Float) {
    val tail = Offset(head.x - dirX * length, head.y - dirY * length)
    drawLine(look.color.copy(alpha = alpha), tail, head, strokeWidth = width, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
    val core = look.core ?: return
    val coreStart = Offset(tail.x + (head.x - tail.x) * 0.3f, tail.y + (head.y - tail.y) * 0.3f)
    drawLine(core.copy(alpha = alpha), coreStart, head, strokeWidth = width * 0.45f, cap = StrokeCap.Round, blendMode = BlendMode.Plus)
    val haloRadius = width * 3.2f
    drawCircle(
        brush = Brush.radialGradient(
            0f to GlowOrange.copy(alpha = 0.3f * alpha),
            1f to Color.Transparent,
            center = head,
            radius = haloRadius,
        ),
        radius = haloRadius,
        center = head,
        blendMode = BlendMode.Plus,
    )
}
