package com.saturne.cut.ui.components.battle.board

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import com.saturne.cut.ui.components.battle.rememberMotionEnabled
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate

/* Halo de la carte qui vient d'être posée : shader AGSL, ou dégradé de repli avant Android 13. */
/** Shader AGSL : anneau d'or qui se propage, halo qui s'éteint et rayons tournants. Android 13+ uniquement. */
private const val PlacementGlowSkSL = """
uniform float2 size;
uniform float2 card;
uniform float progress;
half4 main(float2 coord) {
    float2 c = coord - size * 0.5;
    // Distance signée au bord de la carte (négative dessous, positive au dehors)
    float2 q = abs(c) - card;
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
    float reach = size.x * 0.5 - card.x;
    float rays = pow(0.5 + 0.5 * cos(atan(c.y, c.x) * 10.0 + progress * 2.0), 4.0);
    float ring = exp(-pow((d - progress * reach) / 5.0, 2.0));
    float halo = exp(-max(d, 0.0) / (reach * 0.45)) * (1.0 - progress);
    float a = clamp(ring * 0.9 + halo * (0.35 + 0.85 * rays), 0.0, 1.0) * (1.0 - progress * progress);
    float3 col = mix(float3(1.0, 0.55, 0.15), float3(1.0, 0.92, 0.55), exp(-max(d, 0.0) / (reach * 0.3)));
    return half4(col * a, a);
}
"""

/**
 * Lueur dorée qui jaillit de l'emplacement quand une carte s'y pose (ajout d'un id entre deux compositions).
 * Pas de lueur au premier affichage ; retirer la carte l'éteint aussitôt. Repli en dégradé radial sous Android 13.
 */
@Composable
internal fun placementGlowModifier(cardId: String?, quiet: Boolean = false): Modifier {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    var firstComposition by remember { mutableStateOf(true) }
    LaunchedEffect(cardId) {
        if (firstComposition) {
            firstComposition = false
            return@LaunchedEffect
        }
        if (cardId != null && motion && !quiet) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        } else {
            // Carte retirée en pleine lueur : l'animation annulée ne doit pas rester figée à l'écran
            progress.snapTo(1f)
        }
    }
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(PlacementGlowSkSL) else null }
    // Dessinée dans l'emplacement lui-même : le centre de la lueur est exactement le centre de la carte
    return Modifier.drawBehind {
        val p = progress.value
        if (p >= 1f) return@drawBehind
        // Marge de 70 % de la carte de chaque côté pour laisser la lueur déborder
        val marginX = size.width * 0.7f
        val marginY = size.height * 0.7f
        val glowW = size.width + 2 * marginX
        val glowH = size.height + 2 * marginY
        translate(left = -marginX, top = -marginY) {
            if (Build.VERSION.SDK_INT >= 33 && shader != null) {
                drawGlowShader(shader, p, glowW, glowH, size.width / 2f, size.height / 2f)
            } else {
                drawGlowFallback(p, glowW, glowH)
            }
        }
    }
}

@RequiresApi(33)
private fun DrawScope.drawGlowShader(
    shader: RuntimeShader,
    progress: Float,
    glowW: Float,
    glowH: Float,
    cardHalfW: Float,
    cardHalfH: Float,
) {
    shader.setFloatUniform("size", glowW, glowH)
    shader.setFloatUniform("card", cardHalfW, cardHalfH)
    shader.setFloatUniform("progress", progress)
    drawRect(brush = ShaderBrush(shader), size = Size(glowW, glowH), blendMode = BlendMode.Plus)
}

private fun DrawScope.drawGlowFallback(progress: Float, glowW: Float, glowH: Float) {
    val fade = (1f - progress) * (1f - progress)
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE08A).copy(alpha = 0.7f * fade), Color.Transparent),
            center = Offset(glowW / 2f, glowH / 2f),
            radius = minOf(glowW, glowH) / 2f * (0.35f + 0.65f * progress),
        ),
        size = Size(glowW, glowH),
        blendMode = BlendMode.Plus,
    )
}
