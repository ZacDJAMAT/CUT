package com.saturne.cut.ui.components.battle

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Effets des cartes mythiques, tout en rouge rubis ([BattleColors.Mythic]) : une aura permanente de flammes et de braises
 * tant que la carte est en vie, et un embrasement (flash, ondes de choc, gerbe de braises) quand elle est révélée.
 * Tout est dessiné en phase de rendu à partir d'un temps animé : aucune recomposition.
 */

/** Durée d'un cycle de l'aura : lent, pour une respiration plutôt qu'un clignotement. */
private const val AURA_CYCLE_MILLIS = 2600
/** Durée de l'embrasement d'une carte révélée. */
internal const val IGNITE_MILLIS = 1700

private val EmberOrange = Color(0xFFFFB27A)

/** Temps de l'aura (0 à 1, en boucle). Sans animation (ou carte sans aura), reste figé à mi-cycle : lueur fixe, sans braises. */
@Composable
internal fun rememberAuraTime(active: Boolean, motion: Boolean): State<Float> {
    if (!active || !motion) return remember { mutableFloatStateOf(0.25f) }
    return rememberInfiniteTransition(label = "mythicAura").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(AURA_CYCLE_MILLIS, easing = LinearEasing), RepeatMode.Restart), label = "mythicAuraTime",
    )
}

/** Pseudo-hasard stable (0 à 1) : chaque braise garde toujours la même trajectoire. */
private fun rnd(i: Int, k: Int): Float = abs((sin(i * 12.9898 + k * 78.233) * 43758.5453) % 1.0).toFloat()

/** Lueur derrière la carte : halo rouge en couches qui respire, plus un lit de flammes sous son pied. */
internal fun DrawScope.drawMythicGlow(t: Float, corner: Dp) {
    val breath = 0.5f + 0.5f * sin(t * 2f * PI.toFloat())
    val c = corner.toPx()
    for (k in 3 downTo 1) {
        val grow = k * 3.dp.toPx()
        drawRoundRect(
            color = BattleColors.MythicGlow.copy(alpha = (0.10f + 0.10f * breath) / k * 1.6f),
            topLeft = Offset(-grow, -grow), size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius(c + grow),
        )
    }
    val flameAlpha = 0.45f + 0.25f * breath
    drawRect(
        brush = Brush.radialGradient(
            listOf(BattleColors.Mythic.copy(alpha = flameAlpha), BattleColors.MythicDeep.copy(alpha = flameAlpha * 0.4f), Color.Transparent),
            center = Offset(size.width / 2f, size.height * 0.98f), radius = size.width * 1.05f,
        ),
        topLeft = Offset(-size.width * 0.5f, -size.height * 0.15f), size = Size(size.width * 2f, size.height * 1.3f),
    )
}

/** Braises qui montent le long de la carte et s'éteignent en haut ; [count] selon la taille de la carte. */
internal fun DrawScope.drawMythicEmbers(t: Float, count: Int) {
    val w = size.width
    val h = size.height
    for (i in 0 until count) {
        val p = (t + i.toFloat() / count) % 1f
        val x = w * (0.06f + 0.88f * rnd(i, 1)) + sin(p * 2f * PI.toFloat() * 1.5f + i) * w * 0.05f
        val y = h * (1.02f - p * 1.3f)
        val alpha = sin(p * PI.toFloat()).coerceAtLeast(0f) * 0.95f
        val radius = (1.1f + 1.5f * rnd(i, 2)).dp.toPx() * (1f - 0.45f * p)
        drawCircle(Color.White.copy(alpha = alpha * 0.55f), radius * 0.45f, Offset(x, y))
        drawCircle(lerpColor(BattleColors.Mythic, EmberOrange, p).copy(alpha = alpha), radius, Offset(x, y))
    }
}

private fun lerpColor(a: Color, b: Color, f: Float) = androidx.compose.ui.graphics.lerp(a, b, f.coerceIn(0f, 1f))

private fun easeOut(x: Float): Float { val u = 1f - x.coerceIn(0f, 1f); return 1f - u * u * u }

/** Pic en cloche (0 → 1 → 0) de [t] entre [from] et [to]. */
private fun bell(t: Float, from: Float, to: Float): Float {
    if (t <= from || t >= to) return 0f
    return sin((t - from) / (to - from) * PI.toFloat())
}

/** Agrandissement bref de la carte au moment du choc : 1 → ~1,25 → 1. */
internal fun ignitePunch(t: Float): Float = 1f + 0.25f * bell(t, 0.04f, 0.38f)

/**
 * Embrasement de la révélation, [t] de 0 à 1 : flash blanc-rouge sur la carte, halo, deux ondes de choc qui s'élargissent
 * bien au-delà de la carte, puis une gerbe de braises projetées en rayons.
 */
internal fun DrawScope.drawIgnite(t: Float, corner: Dp) {
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)
    val reach = max(w, h)

    // Halo : la lumière monte vite et retombe
    val halo = bell(t, 0f, 0.55f)
    if (halo > 0f) drawCircle(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.55f * halo), BattleColors.MythicGlow.copy(alpha = 0.55f * halo), Color.Transparent),
            center = center, radius = reach * 1.7f,
        ),
        radius = reach * 1.7f, center = center,
    )

    // Flash sur la carte : blanc au plus fort, rouge en retombant
    val flash = bell(t, 0.02f, 0.30f)
    if (flash > 0f) drawRoundRect(
        color = lerpColor(Color.White, BattleColors.MythicGlow, (t - 0.02f) / 0.28f).copy(alpha = 0.9f * flash),
        cornerRadius = CornerRadius(corner.toPx()), size = size,
    )

    // Deux ondes de choc décalées
    for ((k, start) in listOf(0.08f, 0.2f).withIndex()) {
        val p = ((t - start) / 0.6f)
        if (p <= 0f || p >= 1f) continue
        val e = easeOut(p)
        drawCircle(
            BattleColors.MythicGlow.copy(alpha = (1f - p) * (if (k == 0) 0.95f else 0.6f)),
            radius = reach * (0.35f + 2.2f * e), center = center,
            style = Stroke((5.dp.toPx() * (1f - p) + 1.dp.toPx()) * (if (k == 0) 1f else 0.7f)),
        )
    }

    // Gerbe de braises : projetées en rayons, ralenties par la traînée, éteintes en fin de course
    val burstP = ((t - 0.1f) / 0.75f)
    if (burstP > 0f && burstP < 1f) {
        val count = 16
        val e = easeOut(burstP)
        for (i in 0 until count) {
            val angle = (i * 2f * PI.toFloat() / count) + rnd(i, 3) * 0.6f
            val dist = reach * (0.7f + 1.3f * rnd(i, 4)) * e
            // La pesanteur tire les braises vers le bas en fin de vol
            val pos = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist + reach * 0.35f * burstP * burstP)
            val r = (2.6f + 2f * rnd(i, 5)).dp.toPx() * (1f - 0.65f * burstP)
            val a = (1f - burstP).coerceIn(0f, 1f)
            drawCircle(lerpColor(EmberOrange, BattleColors.Mythic, burstP).copy(alpha = a), r, pos)
            drawCircle(Color.White.copy(alpha = a * 0.6f), r * 0.4f, pos)
        }
    }
}

/** Nombre de braises de l'aura selon la taille de la carte. */
internal fun emberCount(size: CardSize): Int = when (size) {
    CardSize.BOARD -> 6
    CardSize.HAND -> 9
    CardSize.DETAIL -> 12
}
