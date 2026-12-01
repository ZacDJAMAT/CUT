package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Largeur du cône (en fraction de la demi-ouverture) à la lampe et à la cible, comme le shader. */
private const val SPREAD_AT_LAMP = 0.14f
private const val SPREAD_AT_TARGET = 1.3f
/** Le front du faisceau descend jusqu'à l'ouverture et pas plus bas : la carte qui sort ne doit pas être éclairée. */
private const val MAX_REACH = 1f

/** Trois couches de cône emboîtées (halo teinté, rayons, cœur blanchi) : largeur relative et opacité. */
private const val CONE_OUTER = 0
private const val CONE_MID = 1
private const val CONE_INNER = 2
private const val CONE_OUTER_WIDTH = 1f
private const val CONE_MID_WIDTH = 0.6f
private const val CONE_INNER_WIDTH = 0.28f
private const val CONE_OUTER_ALPHA = 0.13f
private const val CONE_MID_ALPHA = 0.12f
private const val CONE_INNER_ALPHA = 0.14f

/** Neuf rayons depuis la lampe, de largeurs pseudo-aléatoires fixes, qui dérivent et scintillent lentement. */
private const val RAY_COUNT = 9
private const val RAY_SPAN = 0.9f
private const val RAY_SWAY = 0.08f
private const val RAY_SWAY_RAD_PER_SECOND = 0.4f
private const val RAY_SWAY_PHASE_STEP_RAD = 1.7f
private const val RAY_FLICKER_RAD_PER_SECOND = 0.9f
private const val RAY_FLICKER_PHASE_STEP_RAD = 1.3f
private const val RAY_FLICKER_BASE = 0.6f
private const val RAY_FLICKER_DEPTH = 0.4f
private const val RAY_WIDTH_SEED = 7
private val RayMinWidth = 4.dp
private val RayMaxWidth = 18.dp
private const val RAY_ALPHA = 0.10f
/** Chaque rayon est tracé en trois tronçons de moins en moins lumineux, pour s'éteindre vers le bas sans dégradé. */
private val RaySegmentEnds = floatArrayOf(0.5f, 0.8f, 1f)
private val RaySegmentAlphas = floatArrayOf(1f, 0.6f, 0.25f)
/** Le chrome passe d'une teinte de rayon à l'autre en deux secondes. */
private const val CHROME_SWAP_HZ = 0.5f

private const val LAMP_HALO_RATIO = 0.5f
private const val LAMP_HALO_ALPHA = 0.8f
/** Nappe plate posée sur l'ouverture ; elle n'apparaît qu'en fin de descente du faisceau. */
private const val POOL_RADIUS_RATIO = 1.6f
private const val POOL_FLATTEN = 0.2f
private const val POOL_ALPHA = 0.55f
private const val POOL_RISE_START = 0.55f

private const val DUST_COUNT = 24
private const val DUST_DRIFT_PER_SECOND = 0.03f
private const val DUST_MIN_SPEED = 0.5f
private const val DUST_SPREAD = 0.8f
private const val DUST_TWINKLE_BASE = 0.45f
private const val DUST_TWINKLE_DEPTH = 0.55f
private const val DUST_TWINKLE_MIN_RAD_PER_SECOND = 1.2f
private const val DUST_TWINKLE_EXTRA_RAD_PER_SECOND = 2.6f
private const val DUST_TWINKLE_PHASE_STEP_RAD = 4f
/** Graines de `hash01` des poussières : abscisse, position de départ, vitesse, taille. */
private const val DUST_X_SEED = 1
private const val DUST_START_SEED = 2
private const val DUST_SPEED_SEED = 3
private const val DUST_SIZE_SEED = 4
private val DustMinRadius = 0.7.dp
private val DustExtraRadius = 1.2.dp
private const val DUST_ALPHA = 0.6f

/** Une couleur sans saturation (commune) reste un gris plus discret, sauf pour le chrome irisé. */
private const val NEUTRAL_GAIN = 0.72f
private const val SATURATION_BOOST = 2f
private const val MIN_CHANNEL = 0.001f
private const val TWO_PI_F = (2 * PI).toFloat()
private const val RAD_TO_DEG = (180.0 / PI).toFloat()

/**
 * Repli Canvas du projecteur (avant l'API 33) : mêmes couches que `PACK_SPOTLIGHT_AGSL`. Les couleurs et leurs
 * dégradés (en espace unité, voir UnitSpace.kt) sont construits une fois par pack dans [setColors] ; à chaque image,
 * le chemin du cône est réécrit en place et les rayons et poussières sont des tracés unis : aucun pinceau recréé.
 */
internal class SpotlightFallbackPaint {
    private val cone = Path()
    private var core = Color.White
    private var tint = Color.White
    private var rayA = Color.White
    private var rayB = Color.White
    private var iridescence = 0f
    private var outerBrush: Brush = Brush.verticalGradient(listOf(tint, Color.Transparent), 0f, 1f)
    private var midBrush: Brush = outerBrush
    private var innerBrush: Brush = outerBrush
    private var lampBrush: Brush = outerBrush
    private var poolBrush: Brush = outerBrush

    /** Couleurs d'un pack, dans l'ordre de `spotlightUniforms`. */
    fun setColors(uniforms: FloatArray) {
        core = uniformColor(uniforms, SPOT_CORE_OFFSET)
        iridescence = uniforms[SPOT_IRIDESCENCE_OFFSET]
        tint = vivid(uniformColor(uniforms, SPOT_GLOW_OFFSET), iridescence)
        rayA = vivid(uniformColor(uniforms, SPOT_RAY_A_OFFSET), iridescence)
        rayB = vivid(uniformColor(uniforms, SPOT_RAY_B_OFFSET), iridescence)
        outerBrush = fadeDown(tint)
        midBrush = fadeDown(rayA)
        innerBrush = fadeDown(core)
        lampBrush = Brush.radialGradient(listOf(core, core.copy(alpha = 0f)), Offset.Zero, 1f)
        poolBrush = Brush.radialGradient(listOf(tint, tint.copy(alpha = 0f)), Offset.Zero, 1f)
    }

    fun DrawScope.draw(time: Float, strength: Float, rise: Float, lamp: Offset, target: Offset, halfWidth: Float) {
        val reach = min(rise, MAX_REACH)
        val end = lamp + (target - lamp) * reach
        for (layer in CONE_OUTER..CONE_INNER) drawCone(layer, lamp, end, halfWidth, reach, strength)
        // En additif, deux tracés pondérés valent un mélange linéaire des deux teintes de rayons
        val swap = 0.5f + 0.5f * sin(time * TWO_PI_F * CHROME_SWAP_HZ) * iridescence
        drawRays(lamp, end, halfWidth * spread(reach), time, swap, strength)
        val lampRadius = halfWidth * LAMP_HALO_RATIO
        inEllipse(lamp, lampRadius, lampRadius) {
            drawCircle(lampBrush, 1f, Offset.Zero, alpha = LAMP_HALO_ALPHA * strength, blendMode = BlendMode.Plus)
        }
        val pool = POOL_ALPHA * strength * smoothstep(POOL_RISE_START, 1f, rise)
        if (pool > 0f) {
            val poolRadius = halfWidth * POOL_RADIUS_RATIO
            inEllipse(target, poolRadius, poolRadius * POOL_FLATTEN) {
                drawCircle(poolBrush, 1f, Offset.Zero, alpha = pool, blendMode = BlendMode.Plus)
            }
        }
        drawDust(lamp, target, halfWidth, reach, time, strength)
    }

    /** Une couche du cône, dans un repère où l'axe lampe → front va de 0 à 1 (le dégradé y est fixe). */
    private fun DrawScope.drawCone(layer: Int, lamp: Offset, end: Offset, halfWidth: Float, reach: Float, strength: Float) {
        val widthRatio = when (layer) {
            CONE_OUTER -> CONE_OUTER_WIDTH
            CONE_MID -> CONE_MID_WIDTH
            else -> CONE_INNER_WIDTH
        }
        val alpha = when (layer) {
            CONE_OUTER -> CONE_OUTER_ALPHA
            CONE_MID -> CONE_MID_ALPHA
            else -> CONE_INNER_ALPHA
        }
        val brush = when (layer) {
            CONE_OUTER -> outerBrush
            CONE_MID -> midBrush
            else -> innerBrush
        }
        val axis = end - lamp
        val length = axis.getDistance()
        if (length <= 0f) return
        val half = halfWidth * widthRatio
        cone.rewind()
        cone.moveTo(-half * SPREAD_AT_LAMP, 0f)
        cone.lineTo(half * SPREAD_AT_LAMP, 0f)
        cone.lineTo(half * spread(reach), 1f)
        cone.lineTo(-half * spread(reach), 1f)
        cone.close()
        translate(lamp.x, lamp.y) {
            rotate(-atan2(axis.x, axis.y) * RAD_TO_DEG, pivot = Offset.Zero) {
                scale(1f, length, pivot = Offset.Zero) {
                    drawPath(cone, brush, alpha = alpha * strength, blendMode = BlendMode.Plus)
                }
            }
        }
    }

    private fun DrawScope.drawRays(lamp: Offset, end: Offset, endHalf: Float, time: Float, swap: Float, strength: Float) {
        for (i in 0 until RAY_COUNT) {
            val u = lerpFloat(-RAY_SPAN, RAY_SPAN, i / (RAY_COUNT - 1f)) +
                RAY_SWAY * sin(time * RAY_SWAY_RAD_PER_SECOND + i * RAY_SWAY_PHASE_STEP_RAD)
            val tip = Offset(end.x + u * endHalf, end.y)
            val width = lerpFloat(RayMinWidth.toPx(), RayMaxWidth.toPx(), hash01(i, RAY_WIDTH_SEED))
            val flicker = RAY_ALPHA * strength *
                (RAY_FLICKER_BASE + RAY_FLICKER_DEPTH * sin(time * RAY_FLICKER_RAD_PER_SECOND + i * RAY_FLICKER_PHASE_STEP_RAD))
            val mixA = if (i % 2 == 0) swap else 1f - swap
            var from = lamp
            for (s in RaySegmentEnds.indices) {
                val to = lamp + (tip - lamp) * RaySegmentEnds[s]
                val a = flicker * RaySegmentAlphas[s]
                drawLine(rayA, from, to, width, StrokeCap.Round, alpha = a * mixA, blendMode = BlendMode.Plus)
                drawLine(rayB, from, to, width, StrokeCap.Round, alpha = a * (1f - mixA), blendMode = BlendMode.Plus)
                from = to
            }
        }
    }

    /** Poussières à positions fixes (graines `hash01`) qui descendent lentement dans le faisceau et scintillent. */
    private fun DrawScope.drawDust(lamp: Offset, target: Offset, halfWidth: Float, reach: Float, time: Float, strength: Float) {
        for (i in 0 until DUST_COUNT) {
            val speed = hash01(i, DUST_SPEED_SEED)
            val raw = hash01(i, DUST_START_SEED) + time * DUST_DRIFT_PER_SECOND * (DUST_MIN_SPEED + speed)
            val k = raw - floor(raw)
            if (k > reach) continue
            val u = (hash01(i, DUST_X_SEED) * 2f - 1f) * DUST_SPREAD
            val center = lamp + (target - lamp) * k + Offset(u * halfWidth * spread(k), 0f)
            val twinkle = max(
                0f,
                DUST_TWINKLE_BASE + DUST_TWINKLE_DEPTH *
                    sin(time * (DUST_TWINKLE_MIN_RAD_PER_SECOND + DUST_TWINKLE_EXTRA_RAD_PER_SECOND * speed) + i * DUST_TWINKLE_PHASE_STEP_RAD),
            )
            val radius = DustMinRadius.toPx() + DustExtraRadius.toPx() * hash01(i, DUST_SIZE_SEED)
            drawCircle(core, radius, center, alpha = DUST_ALPHA * strength * twinkle * sin(k * PI.toFloat()), blendMode = BlendMode.Plus)
        }
    }
}

private fun spread(k: Float) = lerpFloat(SPREAD_AT_LAMP, SPREAD_AT_TARGET, min(k, 1f))

/** Dégradé de [color] vers transparent, de 0 (lampe) à 1 (front du faisceau). */
private fun fadeDown(color: Color): Brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0f)), 0f, 1f)

private fun uniformColor(uniforms: FloatArray, offset: Int) = Color(uniforms[offset], uniforms[offset + 1], uniforms[offset + 2])

/** Teinte ravivée, comme `vivid` dans le shader : divisée par sa composante maximale, plus discrète si elle est grise. */
private fun vivid(color: Color, iridescence: Float): Color {
    val hi = max(max(color.red, color.green), max(color.blue, MIN_CHANNEL))
    val lo = min(color.red, min(color.green, color.blue))
    val gain = lerpFloat(NEUTRAL_GAIN, 1f, max(((hi - lo) / hi * SATURATION_BOOST).coerceIn(0f, 1f), iridescence))
    return Color(color.red / hi * gain, color.green / hi * gain, color.blue / hi * gain)
}
