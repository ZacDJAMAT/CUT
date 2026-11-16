package com.saturne.cut.ui.screens.packopening.components.animations

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Animation de brillance holographique pour carte RARE.
 *
 * Inspirée des finitions Premium Foil des TCG (Pokémon TCG Pocket, WAX) :
 * - Lumière intégrée qui fait corps avec le matériau de la carte.
 * - Reflet diagonal satiné très doux avec dégradé diffus et soyeux.
 * - Transparence translucide laissant parfaitement transparaître l'affiche et le ticket.
 * - Fine illumination de contour (Border Sheen) saphir intégrée à la découpe.
 * - Évanouissement propre dès progress ~0.85 pour permettre un passage instantané à la carte suivante.
 */
@Composable
fun RareCardShineAnimation(
    progress: Float,
    modifier: Modifier = Modifier,
    glowColor: Color = Color(0xFFCFE0F3),
) {
    val cardModifier = modifier
        .requiredSize(width = 240.dp, height = 436.dp)
        .clip(RoundedCornerShape(12.dp))

    Box(modifier = cardModifier) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RareCardHoloShader(
                progress = progress,
                glowColor = glowColor,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            RareCardHoloFallback(
                progress = progress,
                glowColor = glowColor,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun RareCardHoloShader(
    progress: Float,
    glowColor: Color,
    modifier: Modifier,
) {
    val shader = remember { RuntimeShader(RARE_CARD_HOLO_SHADER) }
    val brush = remember(shader) { ShaderBrush(shader) }

    Canvas(modifier = modifier) {
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("progress", progress)
        shader.setFloatUniform("glowColor", glowColor.red, glowColor.green, glowColor.blue)
        drawRect(brush = brush, blendMode = BlendMode.Screen)
    }
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Repli Canvas (API < 33) reproduisant le reflet satiné translucide.
 */
@Composable
private fun RareCardHoloFallback(
    progress: Float,
    glowColor: Color,
    modifier: Modifier,
) {
    Canvas(modifier = modifier) {
        val cornerRadius = 12.dp.toPx()
        val clip = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    radiusX = cornerRadius,
                    radiusY = cornerRadius,
                ),
            )
        }

        // L'effet apparaît doucement puis s'éteint complètement dès 0.85 pour être prêt à glisser
        val enterFade = smoothstep(0f, 0.18f, progress)
        val exitFade = 1f - smoothstep(0.68f, 0.86f, progress)
        val envelope = enterFade * exitFade

        // Couleurs translucides bleu saphir / nacre
        val sheenColor = lerp(glowColor, Color.White, 0.45f)
        val sheenGlow = glowColor.copy(alpha = 0.12f * envelope)
        val sheenCore = sheenColor.copy(alpha = 0.24f * envelope)
        val borderHighlight = glowColor.copy(alpha = 0.18f * envelope)

        // Balayage fluide traversant la carte
        val sweepT = smoothstep(0f, 1f, progress)
        val sweepSpan = size.width * 2.6f + size.height * 1.5f
        val sweepX = (sweepT * sweepSpan) - (size.width * 0.95f)

        clipPath(clip) {
            // 1. Fine lueur sur la bordure de la carte
            drawRoundRect(
                color = borderHighlight,
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius, cornerRadius),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx()),
                blendMode = BlendMode.Screen,
            )

            // 2. Faisceau satiné translucide (aucune cassure, très doux)
            rotate(degrees = -30f, pivot = Offset(size.width / 2f, size.height / 2f)) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        0.0f to Color.Transparent,
                        0.25f to sheenGlow.copy(alpha = sheenGlow.alpha * 0.2f),
                        0.42f to sheenGlow,
                        0.49f to sheenCore,
                        0.51f to sheenCore,
                        0.58f to sheenGlow,
                        0.75f to sheenGlow.copy(alpha = sheenGlow.alpha * 0.2f),
                        1.0f to Color.Transparent,
                        startX = sweepX - (size.width * 0.50f),
                        endX = sweepX + (size.width * 0.50f),
                    ),
                    blendMode = BlendMode.Screen,
                )
            }
        }
    }
}

/**
 * Shader AGSL pour Android 13+ (Tiramisu).
 *
 * Implémente un reflet satiné pur "Premium Card Foil" :
 * - Border illumination discrète (1.5dp) sur les coins arrondis.
 * - Large faisceau diagonal doux (~30°), translucide, qui s'intègre harmonieusement sur la carte.
 * - Courbes cubiques adoucies (smoothstep) pour éliminer toute démarcation nette.
 * - Disparition complète à progress ~0.85 pour enchaîner sans latence perçue avec le swipe/tap.
 */
private const val RARE_CARD_HOLO_SHADER = """
uniform float2 resolution;
uniform float progress;
uniform float3 glowColor;

float roundedBoxDistance(float2 p, float2 halfSize, float radius) {
    float2 cornerDist = abs(p) - halfSize + radius;
    return min(max(cornerDist.x, cornerDist.y), 0.0) +
        length(max(cornerDist, 0.0)) - radius;
}

half4 main(float2 fragmentCoordinate) {
    float2 uv = fragmentCoordinate / resolution;
    float aspect = resolution.y / resolution.x;
    float2 cardCenter = resolution * 0.5;
    float cardRadius = 12.0 * (resolution.x / 240.0);

    float distCard = roundedBoxDistance(fragmentCoordinate - cardCenter, cardCenter, cardRadius);
    float cardMask = 1.0 - smoothstep(0.0, 1.5, distCard);

    // 1. Fine illumination de tranche/bordure intégrée au contour
    float borderDist = abs(distCard + 1.5);
    float borderSheen = 1.0 - smoothstep(0.0, 2.5, borderDist);

    // 2. Reflet diagonal soyeux et large (~30°)
    float2 p = uv * float2(1.0, aspect);
    float diag = p.x * 0.86 + p.y * 0.50;

    // Déplacement fluide d'un bout à l'autre
    float sweepT = smoothstep(0.0, 1.0, progress);
    float sweepPos = mix(-0.60, 2.45, sweepT);
    float distToSweep = abs(diag - sweepPos);

    // Faisceau translucide étalé (bande diffuse douce + cœur satiné discret)
    float wideHalo = max(1.0 - distToSweep / 0.55, 0.0);
    wideHalo = pow(max(wideHalo, 0.0), 2.5) * 0.16;

    float sheenBand = 1.0 - smoothstep(0.0, 0.18, distToSweep);
    sheenBand = pow(max(sheenBand, 0.0), 1.8) * 0.20;

    float sheenCore = 1.0 - smoothstep(0.0, 0.06, distToSweep);
    sheenCore = pow(max(sheenCore, 0.0), 1.5) * 0.16;

    // Enveloppe d'entrée et de sortie : s'éteint complètement dès 0.85
    float enterFade = smoothstep(0.0, 0.18, progress);
    float exitFade = 1.0 - smoothstep(0.68, 0.86, progress);
    float envelope = enterFade * exitFade;

    // Teintes de la rareté & nacrée translucides
    float3 tint = glowColor;
    float3 pearlSheen = mix(glowColor, float3(1.0, 1.0, 1.0), 0.50);

    float3 colorOutput = (tint * (wideHalo + borderSheen * 0.15) +
                          pearlSheen * (sheenBand + sheenCore)) * envelope * cardMask;

    float alpha = max(colorOutput.r, max(colorOutput.g, colorOutput.b));
    alpha = clamp(alpha, 0.0, 1.0);

    return half4(half3(colorOutput), half(alpha));
}
"""
