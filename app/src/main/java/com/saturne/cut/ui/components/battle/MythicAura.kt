package com.saturne.cut.ui.components.battle

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Effets des cartes mythiques, tout en rouge rubis ([BattleColors.Mythic]) : une aura permanente de flammes et de braises
 * tant que la carte est en vie, et un embrasement à sa révélation (le gros de l'effet est l'onde de choc plein écran, voir IgniteBlast.kt).
 * Sur Android 13+ l'aura et l'onde sont des shaders AGSL (MythicShaders.kt) ; en dessous, un dessin Canvas plus simple.
 * Tout est dessiné en phase de rendu à partir d'un temps animé : aucune recomposition.
 */

/** Durée d'un cycle de l'aura Canvas (repli), en secondes. */
private const val AURA_CYCLE_SECONDS = 2.6f
/** Temps figé quand les animations sont réduites : une image de flammes, sans mouvement. */
private const val STATIC_TIME = 3.1f
/** Durée de l'embrasement de la carte elle-même (flash et gonflement). */
internal const val IGNITE_MILLIS = 1700

/** Marges du rectangle des flammes autour de la carte, en fraction de sa largeur (côtés) et de sa hauteur (haut, bas). */
private const val FLAME_PAD_SIDE = 0.25f
private const val FLAME_PAD_TOP = 0.28f
private const val FLAME_PAD_BOTTOM = 0.12f
/** Intensité maximale des bouffées de flamme devant la carte (la couche est plus discrète que l'aura de derrière). */
private const val FRONT_FLAME_STRENGTH = 0.6f

private val EmberOrange = Color(0xFFFFB27A)

/** Temps de l'aura, en secondes. Sans animation (ou carte sans aura) : figé, l'aura n'est qu'une image fixe. */
@Composable
internal fun rememberMythicTime(active: Boolean, motion: Boolean): State<Float> {
    if (!active || !motion) return remember { mutableFloatStateOf(STATIC_TIME) }
    return rememberEffectTime()
}

/** Flammes derrière la carte (shader sur Android 13+, halo Canvas sinon). [seed] décale les flammes d'une carte à l'autre. */
@Composable
internal fun MythicFlames(seed: Float, corner: Dp, time: State<Float>, modifier: Modifier = Modifier, front: Boolean = false) {
    val shader = remember { createMythicShader(FLAME_AURA_AGSL) }
    val brush = remember(shader) { createMythicBrush(shader) }
    Box(
        modifier.drawBehind {
            if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) {
                if (front) {
                    // Devant la carte, par bouffées : la flamme déborde sur l'affiche une fraction de seconde, puis retombe
                    val burst = 0.5f + 0.5f * sin(time.value * 0.9f + seed * 6.283f)
                    val strength = burst.toDouble().pow(10.0).toFloat() * FRONT_FLAME_STRENGTH
                    if (strength > 0.01f) drawAuraShader(shader, brush, seed, time.value, corner.toPx(), strength)
                } else {
                    drawAuraShader(shader, brush, seed, time.value, corner.toPx(), 1f)
                }
            } else if (!front) {
                drawMythicGlow((time.value / AURA_CYCLE_SECONDS) % 1f, corner)
            }
        },
    )
}

/** Braises devant la carte (shader sur Android 13+, particules Canvas sinon). */
@Composable
internal fun MythicEmbers(seed: Float, count: Int, time: State<Float>, modifier: Modifier = Modifier) {
    val shader = remember { createMythicShader(EMBER_AURA_AGSL) }
    val brush = remember(shader) { createMythicBrush(shader) }
    Box(
        modifier.drawBehind {
            if (Build.VERSION.SDK_INT >= 33 && shader != null && brush != null) {
                drawAuraShader(shader, brush, seed, time.value, corner = null, strength = 1f)
            } else {
                drawMythicEmbers((time.value / AURA_CYCLE_SECONDS) % 1f, count)
            }
        },
    )
}

/** Dessine un shader d'aura dans un rectangle qui déborde de la carte (surtout vers le haut), additivement. */
@RequiresApi(33)
private fun DrawScope.drawAuraShader(shader: RuntimeShader, brush: ShaderBrush, seed: Float, time: Float, corner: Float?, strength: Float) {
    val w = size.width
    val h = size.height
    val padX = w * FLAME_PAD_SIDE
    val padTop = h * FLAME_PAD_TOP
    shader.setFloatUniform("card", padX, padTop, padX + w, padTop + h)
    corner?.let { shader.setFloatUniform("corner", it) }
    shader.setFloatUniform("time", time)
    shader.setFloatUniform("seed", seed)
    shader.setFloatUniform("strength", strength)
    translate(-padX, -padTop) {
        drawRect(brush, size = Size(w + 2f * padX, h + padTop + h * FLAME_PAD_BOTTOM), blendMode = BlendMode.Plus)
    }
}

// --- Replis Canvas (Android 12 et moins, ou shader refusé) ---------------------------------------

/** Pseudo-hasard stable (0 à 1) : chaque braise garde toujours la même trajectoire. */
private fun rnd(i: Int, k: Int): Float = abs((sin(i * 12.9898 + k * 78.233) * 43758.5453) % 1.0).toFloat()

/** Lueur derrière la carte : halo rouge en couches qui respire, plus un lit de flammes sous son pied. */
private fun DrawScope.drawMythicGlow(t: Float, corner: Dp) {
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
private fun DrawScope.drawMythicEmbers(t: Float, count: Int) {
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
 * Embrasement de la carte, [t] de 0 à 1 : halo de lumière et flash blanc-rouge sur la carte. Si [full] (pas d'onde de choc plein écran),
 * il ajoute deux ondes de choc en anneaux et une gerbe de braises.
 */
internal fun DrawScope.drawIgnite(t: Float, corner: Dp, full: Boolean) {
    val w = size.width
    val h = size.height
    val center = Offset(w / 2f, h / 2f)
    val reach = max(w, h)

    val halo = bell(t, 0f, 0.55f)
    if (halo > 0f) drawCircle(
        Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.55f * halo), BattleColors.MythicGlow.copy(alpha = 0.55f * halo), Color.Transparent),
            center = center, radius = reach * 1.7f,
        ),
        radius = reach * 1.7f, center = center,
    )

    val flash = bell(t, 0.02f, 0.30f)
    if (flash > 0f) drawRoundRect(
        color = lerpColor(Color.White, BattleColors.MythicGlow, (t - 0.02f) / 0.28f).copy(alpha = 0.9f * flash),
        cornerRadius = CornerRadius(corner.toPx()), size = size,
    )
    if (!full) return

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

    val burstP = ((t - 0.1f) / 0.75f)
    if (burstP > 0f && burstP < 1f) {
        val count = 16
        val e = easeOut(burstP)
        for (i in 0 until count) {
            val angle = (i * 2f * PI.toFloat() / count) + rnd(i, 3) * 0.6f
            val dist = reach * (0.7f + 1.3f * rnd(i, 4)) * e
            val pos = Offset(center.x + cos(angle) * dist, center.y + sin(angle) * dist + reach * 0.35f * burstP * burstP)
            val r = (2.6f + 2f * rnd(i, 5)).dp.toPx() * (1f - 0.65f * burstP)
            val a = (1f - burstP).coerceIn(0f, 1f)
            drawCircle(lerpColor(EmberOrange, BattleColors.Mythic, burstP).copy(alpha = a), r, pos)
            drawCircle(Color.White.copy(alpha = a * 0.6f), r * 0.4f, pos)
        }
    }
}

/** Nombre de braises du repli Canvas selon la taille de la carte. */
internal fun emberCount(size: CardSize): Int = when (size) {
    CardSize.BOARD -> 6
    CardSize.HAND -> 9
    CardSize.DETAIL -> 12
}
