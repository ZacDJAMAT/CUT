package com.saturne.cut.ui.components.battle

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** Le halo des effets déborde de la pastille : sa box fait 1.6× la taille de la pastille. */
private const val EFFECT_SCALE = 1.6f

/** Part du rayon où commence la flamme qui passe par-dessus le badge : elle chevauche son bord. */
private const val OVERLAY_RING = 0.85f

private const val PI_F = 3.1415927f

/** Réglages d'une flamme : couleurs du pied (base) vers la pointe, hauteur relative au rayon et intensité. */
internal data class FlameStyle(
    val base: Color,
    val tip: Color,
    val height: Float,
    val strength: Float,
)

/** Flamme bleue électrique (orbe d'énergie, coût). */
internal val ElectricFlame = FlameStyle(
    base = Color(0f, 0.9f, 1f),
    tip = Color(0.05f, 0.25f, 0.9f),
    height = 0.7f,
    strength = 1.3f,
)

/** Flamme rouge plus haute et plus dense (attaque). */
internal val InfernoFlame = FlameStyle(
    base = Color(1f, 0.6f, 0.1f),
    tip = Color(0.8f, 0.08f, 0.02f),
    height = 0.8f,
    strength = 1.5f,
)

private val SparkColor = Color(0xFF5DF298)
private const val SPARK_COUNT = 4
private const val TWO_PI = 6.2831855f

private const val FLAME_RING_AGSL = """
uniform float2 size;
uniform float time;
uniform float radius;
uniform float flameHeight;
uniform float strength;
uniform float3 baseColor;
uniform float3 tipColor;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

half4 main(float2 fragCoord) {
    float2 d = fragCoord - size * 0.5;
    float r = length(d);
    float ang = atan(d.y, d.x);
    float2 ring = float2(cos(ang), sin(ang)); // bruit périodique autour du cercle

    // Deux octaves qui montent, pour des langues de flamme irrégulières
    float n = noise(ring * 2.0 + float2(0.0, -time * 2.0)) * 0.65
            + noise(ring * 5.0 + float2(0.0, -time * 4.0)) * 0.35;

    float t = clamp((r - radius) / (flameHeight * n + 0.001), 0.0, 1.0);
    float a = clamp(step(radius, r) * pow(1.0 - t, 1.6) * strength, 0.0, 1.0);
    float3 col = mix(baseColor, tipColor, t);
    return half4(half3(col * a), half(a));
}
"""

private const val LIGHTNING_AGSL = """
uniform float2 size;
uniform float time;
uniform float radius;
uniform float boltAmount;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + float2(1.0, 0.0)), u.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), u.x),
        u.y
    );
}

// Un éclair : une frappe par tranche de temps, présente une fois sur deux, direction et timing aléatoires
float lightning(float2 d, float r, float radius, float t, float rate, float channel) {
    float s = t * rate + channel;
    float slot = floor(s);
    float phase = fract(s);
    if (hash(float2(slot, channel)) < 0.5) {
        return 0.0;
    }
    float flash = exp(-phase * 9.0);
    float flicker = 0.6 + 0.4 * hash(float2(floor(t * 40.0), channel));
    float base = hash(float2(slot, channel + 3.0)) * 6.2831853; // direction aléatoire
    float seed = slot * 1.7 + channel * 5.3;
    float len = radius * 0.7;
    float2 u = float2(cos(base), sin(base));
    float along = dot(d, u);
    float perp = dot(d, float2(-u.y, u.x));
    float dist;
    float reach;
    if (hash(float2(slot, channel + 7.0)) < 0.25) {
        // Éclair traversant l'orbe : une corde passant par le centre, zigzaguée
        float target = (noise(float2(along * 0.12, seed)) - 0.5) * radius * 0.35;
        dist = abs(perp - target);
        reach = clamp(1.0 - max(abs(along) - radius, 0.0) / len, 0.0, 1.0);
    } else {
        // Éclair sortant : part du bord de l'orbe vers l'extérieur
        float jag = (noise(float2(r * 0.15, seed)) - 0.5) * 0.5; // zigzag
        float delta = atan(d.y, d.x) - base - jag;
        delta = atan(sin(delta), cos(delta));
        dist = abs(delta) * r;
        reach = clamp(1.0 - (r - radius) / len, 0.0, 1.0) * step(radius, r);
    }
    float core = exp(-dist * dist / 0.9) * reach;
    float glow = exp(-dist * dist / 16.0) * reach * 0.5;
    return (core + glow) * flash * flicker;
}

half4 main(float2 fragCoord) {
    float2 d = fragCoord - size * 0.5;
    float r = length(d);
    float bolt = (lightning(d, r, radius, time, 1.1, 0.0)
                + lightning(d, r, radius, time, 0.7, 0.37)) * boltAmount;
    // Premultiplié : la couleur ne dépasse jamais l'alpha
    float alpha = clamp(bolt, 0.0, 1.0);
    return half4(half3(float3(0.55, 0.9, 1.0) * alpha), half(alpha));
}
"""

/**
 * Pastille avec effets de fond, qui ne change pas son layout : la flamme, les « + » et les éclairs
 * débordent de [size]. Le contenu est centré dans une box de [size].
 * Flamme et « + » passent aussi par-dessus le contenu de temps en temps.
 */
@Composable
internal fun EffectBox(
    size: Dp,
    modifier: Modifier = Modifier,
    flame: FlameStyle? = null,
    lightning: Boolean = false,
    sparks: Boolean = false,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        val halo = Modifier.requiredSize(size * EFFECT_SCALE)
        if (flame != null) FlameAura(halo, flame)
        if (sparks) PlusSparks(halo, front = false)
        content()
        if (flame != null) FlameAura(halo, flame, overlay = true)
        if (sparks) PlusSparks(halo, front = true)
        if (lightning) LightningOverlay(halo)
    }
}

/** Temps continu en secondes, partagé par les shaders et les particules : lu en phase de dessin uniquement. */
@Composable
internal fun rememberEffectTime(): State<Float> {
    val transition = rememberInfiniteTransition(label = "effectTime")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f, // 1 unité par seconde
        animationSpec = infiniteRepeatable(tween(1_000_000, easing = LinearEasing)),
        label = "effectTimeValue",
    )
}

/**
 * Flamme animée en anneau autour de la pastille, rendue par un RuntimeShader AGSL (API 33+).
 * En [overlay], elle ne se dessine que par bref passage, par-dessus le contenu.
 */
@Composable
private fun FlameAura(modifier: Modifier, style: FlameStyle, overlay: Boolean = false) {
    if (Build.VERSION.SDK_INT < 33) return

    val motion = rememberMotionEnabled()
    val time by rememberEffectTime()
    val phase = remember { Random.nextFloat() }
    val shader = remember { RuntimeShader(FLAME_RING_AGSL) }
    val brush = remember { ShaderBrush(shader) }

    Box(
        modifier.drawWithCache {
            // Rayon de la pastille dans cette box : box = 1.6 × pastille, donc pastille = box / 1.6 × 0.44
            val orbRadius = size.minDimension / EFFECT_SCALE * 0.44f
            val ringRadius = if (overlay) orbRadius * OVERLAY_RING else orbRadius
            onDrawBehind {
                val flare = if (!overlay) 1f else if (motion) flareAt(time, phase) else 0f
                if (flare <= 0f) return@onDrawBehind
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("radius", ringRadius)
                shader.setFloatUniform("flameHeight", orbRadius * style.height)
                shader.setFloatUniform("strength", style.strength * flare)
                shader.setFloatUniform("baseColor", style.base.red, style.base.green, style.base.blue)
                shader.setFloatUniform("tipColor", style.tip.red, style.tip.green, style.tip.blue)
                // Lu uniquement en phase de dessin : pas de recomposition à chaque frame
                shader.setFloatUniform("time", if (motion) time else 0f)
                drawRect(brush)
            }
        }
    )
}

/** Éclairs bleus aléatoires, dessinés par-dessus la pastille, y compris en la traversant (API 33+). */
@Composable
private fun LightningOverlay(modifier: Modifier) {
    if (Build.VERSION.SDK_INT < 33) return

    val motion = rememberMotionEnabled()
    val time by rememberEffectTime()
    val shader = remember { RuntimeShader(LIGHTNING_AGSL) }
    val brush = remember { ShaderBrush(shader) }

    Box(
        modifier.drawWithCache {
            val orbRadius = size.minDimension / EFFECT_SCALE * 0.44f
            onDrawBehind {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("radius", orbRadius)
                shader.setFloatUniform("boltAmount", if (motion) 1f else 0f)
                shader.setFloatUniform("time", time)
                drawRect(brush)
            }
        }
    )
}

/**
 * « + » verts qui montent en tournant autour de la pastille, en fondu (tous niveaux d'API).
 * [front] : dessine seulement les « + » qui passent par-dessus le contenu ce cycle-ci.
 */
@Composable
private fun PlusSparks(modifier: Modifier, front: Boolean) {
    val motion = rememberMotionEnabled()
    val time by rememberEffectTime()

    Box(
        modifier.drawWithCache {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val orbit = size.minDimension * 0.3f
            val rise = size.minDimension * 0.3f
            val arm = 2.2.dp.toPx()
            val stroke = 1.2.dp.toPx()
            onDrawBehind {
                if (!motion) return@onDrawBehind
                for (i in 0 until SPARK_COUNT) {
                    val seed = i / SPARK_COUNT.toFloat()
                    // Vitesses légèrement différentes : les « + » ne partent pas en rythme
                    val speed = 0.25f + 0.1f * (i % 3)
                    // Un « + » sur quatre passe par-dessus le badge, tiré à chaque cycle
                    val cycle = floor(time * speed + seed)
                    val onTop = fract(sin(cycle * 12.9898f + i * 78.233f) * 43758.547f) < 0.25f
                    if (onTop != front) continue

                    val life = fract(time * speed + seed)
                    val angle = seed * TWO_PI
                    val radial = orbit * (0.9f + 0.4f * life)
                    val x = cx + cos(angle) * radial
                    val y = cy + sin(angle) * radial - life * rise
                    val color = SparkColor.copy(alpha = sin(life * PI_F) * 0.9f)
                    drawLine(color, Offset(x - arm, y), Offset(x + arm, y), stroke, StrokeCap.Round)
                    drawLine(color, Offset(x, y - arm), Offset(x, y + arm), stroke, StrokeCap.Round)
                }
            }
        }
    )
}

/** Enveloppe 0..1 : un bref passage par-dessus le badge, environ toutes les 5 secondes. */
private fun flareAt(time: Float, phase: Float): Float {
    val p = fract(time * 0.2f + phase)
    return if (p < 0.12f) sin(p / 0.12f * PI_F) else 0f
}

private fun fract(x: Float): Float = x - floor(x)
