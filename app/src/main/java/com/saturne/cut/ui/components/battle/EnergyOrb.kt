package com.saturne.cut.ui.components.battle

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Orbe d'énergie avec aura de flamme bleue :
 * Affiche uniquement le chiffre d'énergie restante en grand format sur une aura de plasma bleu électrique.
 * Une flamme et des éclairs AGSL animés l'entourent (API 33+ uniquement).
 */
@Composable
fun EnergyOrb(
    remaining: Int,
    total: Int = remaining,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
) {
    val motion = rememberMotionEnabled()
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(remaining) {
        if (motion) {
            pulse.animateTo(1.18f, tween(70))
            pulse.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        // Les box d'effets sont 1.6× plus grandes que l'orbe, sans changer le layout
        FlameAura(modifier = Modifier.requiredSize(size * 1.6f))

        Box(
            modifier = Modifier
                .size(size)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Énergie restante : $remaining"
                }
                .graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                    shadowElevation = 10.dp.toPx()
                }
                .drawWithCache {
                    val c = Offset(this.size.width / 2f, this.size.height / 2f)
                    val minDim = this.size.minDimension
                    val orbR = minDim * 0.44f

                    // 1. Aura extérieure de flamme bleue électrique rayonnante
                    val flameAura = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00E5FF).copy(alpha = 0.65f), // Cyan étincelant
                            Color(0xFF2E8BFF).copy(alpha = 0.45f), // Bleu flamme
                            Color(0xFF0A3A8F).copy(alpha = 0.20f), // Bleu profond
                            Color.Transparent,
                        ),
                        center = c,
                        radius = minDim / 1.6f,
                    )

                    // 2. Coeur de flamme plasma bleu profond
                    val plasmaCore = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF80E5FF),
                            Color(0xFF00B0FF),
                            Color(0xFF1565C0),
                            Color(0xFF0D2554),
                            Color(0xFF040E22),
                        ),
                        center = Offset(c.x - orbR * 0.25f, c.y - orbR * 0.35f),
                        radius = orbR * 1.4f,
                    )

                    onDrawBehind {
                        // Dessin de l'aura
                        drawCircle(flameAura)
                        // Dessin du coeur de flamme
                        drawCircle(plasmaCore, radius = orbR)
                        // Cerclage néon extérieur
                        drawCircle(
                            color = Color.White,
                            radius = orbR,
                            style = Stroke(2.2.dp.toPx()),
                        )
                        // Anneau interne cyan
                        drawCircle(
                            color = Color(0xFF00E5FF).copy(alpha = 0.75f),
                            radius = orbR - 1.8.dp.toPx(),
                            style = Stroke(1.2.dp.toPx()),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val textSize = fixedSp(size * 0.48f)

            Box(contentAlignment = Alignment.Center) {
                // Contour noir
                Text(
                    text = remaining.toString(),
                    color = Color.Black,
                    fontSize = textSize,
                    fontWeight = FontWeight.Black,
                    style = androidx.compose.ui.text.TextStyle(
                        drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 4f,
                            join = androidx.compose.ui.graphics.StrokeJoin.Round
                        )
                    ),
                )
                // Texte blanc
                Text(
                    text = remaining.toString(),
                    color = Color.White,
                    fontSize = textSize,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier.clearAndSetSemantics { },
                )
            }
        }

        // Éclairs au-dessus de l'orbe, pour qu'ils puissent la traverser
        LightningOverlay(modifier = Modifier.requiredSize(size * 1.6f))
    }
}

private const val FLAME_RING_AGSL = """
uniform float2 size;
uniform float time;
uniform float radius;
uniform float flameHeight;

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
    float a = step(radius, r) * pow(1.0 - t, 1.6);
    float3 col = mix(float3(0.0, 0.9, 1.0), float3(0.05, 0.25, 0.9), t); // cyan à la base, bleu en pointe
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

/** Temps continu en secondes, partagé par les shaders : lu en phase de dessin uniquement. */
@Composable
private fun rememberShaderTime(): State<Float> {
    val transition = rememberInfiniteTransition(label = "shaderTime")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f, // 1 unité par seconde
        animationSpec = infiniteRepeatable(tween(1_000_000, easing = LinearEasing)),
        label = "shaderTimeValue",
    )
}

/**
 * Flamme bleue animée autour de l'orbe, rendue par un RuntimeShader AGSL.
 * Sur API < 33, rien n'est dessiné : l'orbe garde son aura statique.
 */
@Composable
private fun FlameAura(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < 33) return

    val motion = rememberMotionEnabled()
    val time by rememberShaderTime()
    val shader = remember { RuntimeShader(FLAME_RING_AGSL) }
    val brush = remember { ShaderBrush(shader) }

    Box(
        modifier.drawWithCache {
            // Rayon de l'orbe dans cette box : box = 1.6 × orbe, donc orbe = box / 1.6 × 0.44
            val orbRadius = size.minDimension / 1.6f * 0.44f
            onDrawBehind {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("radius", orbRadius)
                shader.setFloatUniform("flameHeight", orbRadius * 0.45f)
                shader.setFloatUniform("time", if (motion) time else 0f)
                drawRect(brush)
            }
        }
    )
}

/**
 * Éclairs bleus aléatoires, dessinés par-dessus l'orbe (API 33+ uniquement).
 */
@Composable
private fun LightningOverlay(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < 33) return

    val motion = rememberMotionEnabled()
    val time by rememberShaderTime()
    val shader = remember { RuntimeShader(LIGHTNING_AGSL) }
    val brush = remember { ShaderBrush(shader) }

    Box(
        modifier.drawWithCache {
            val orbRadius = size.minDimension / 1.6f * 0.44f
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

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "EnergyOrb Flame Preview")
@Composable
private fun EnergyOrbPreview() {
    EnergyOrb(remaining = 5, size = 68.dp)
}
