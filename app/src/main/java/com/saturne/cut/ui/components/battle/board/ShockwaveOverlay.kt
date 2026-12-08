package com.saturne.cut.ui.components.battle.board

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

/** Durée de l'onde, du camp qui attaque jusqu'au bord opposé de la salle. */
private const val SHOCKWAVE_MILLIS = 1100

/** L'onde met ce temps à atteindre le camp touché : la secousse, la vibration et les bulles de dégâts attendent ce délai. */
const val IMPACT_DELAY_MILLIS = 400L

/** Rouge des dégâts, pour les deux camps. */
private val ShockwaveRed = Color(0xFFFF4B3E)

/**
 * Shader AGSL de l'onde de choc, centré sur le bord extérieur du camp qui attaque :
 * - front d'onde aplati (arc qui balaie la salle) avec aberration chromatique (rouge, orange, jaune pâle décalés) ;
 * - sillage ondulé et grainé derrière le front ;
 * - éclat d'impact sur le camp touché quand le front l'atteint.
 */
private const val ShockwaveSkSL = """
uniform float2 size;
uniform float2 origin;
uniform float progress;
uniform float3 tint;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

float ringAt(float d, float r, float w) {
    float x = (d - r) / w;
    return exp(-x * x);
}

half4 main(float2 coord) {
    float2 p = coord - origin;
    // Distance aplatie en largeur : le front est un arc large, pas un cercle
    float d = length(float2(p.x * 0.6, p.y));
    float r = progress * size.y * 1.05;
    float w = size.y * (0.045 + 0.03 * progress);

    // Aberration chromatique : trois anneaux légèrement décalés
    float cr = ringAt(d, r + w * 0.55, w);
    float cg = ringAt(d, r, w * 0.9);
    float cb = ringAt(d, r - w * 0.55, w * 0.8);

    // Sillage derrière le front : ondulations et grain
    float behind = smoothstep(r - size.y * 0.32, r, d) * (1.0 - smoothstep(r, r + w * 0.4, d));
    float ripple = 0.6 + 0.4 * sin(d * 0.5 - progress * 34.0);
    float grain = 0.8 + 0.4 * hash(floor(coord * 0.7));

    // Éclat d'impact sur le camp touché, au moment où le front arrive
    float2 target = float2(size.x * 0.5, size.y - origin.y);
    float dist = length(coord - target) / (size.y * 0.3);
    float timing = (progress - 0.45) / 0.1;
    float hit = exp(-dist * dist) * exp(-timing * timing);

    float fade = smoothstep(0.0, 0.05, progress) * (1.0 - progress) * (1.0 - 0.5 * progress);
    float3 col = float3(cr * 1.1, cg * 0.75, cb * 0.45) + tint * (behind * 0.4 * ripple + hit * 0.9);
    col *= grain * fade;
    float a = clamp(max(max(cr, cg), cb) + behind * 0.3 + hit * 0.6, 0.0, 1.0) * fade;
    return half4(col, a);
}
"""

/**
 * Onde de choc d'une attaque : part du bord du camp qui attaque ([RoomAttack.THEIRS] : haut, [RoomAttack.MINE] : bas)
 * et traverse la salle vers le camp touché. Se rejoue à chaque changement de [attack]. Repli en anneau dégradé avant Android 13.
 */
@Composable
internal fun ShockwaveOverlay(attack: RoomAttack, modifier: Modifier = Modifier) {
    val motion = rememberMotionEnabled()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(attack) {
        if (attack != RoomAttack.NONE && motion) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(SHOCKWAVE_MILLIS, easing = LinearOutSlowInEasing))
        }
    }
    val shader = remember { if (Build.VERSION.SDK_INT >= 33) RuntimeShader(ShockwaveSkSL) else null }
    Box(
        modifier.drawBehind {
            val p = progress.value
            if (attack == RoomAttack.NONE || p >= 1f) return@drawBehind
            val origin = Offset(size.width / 2f, if (attack == RoomAttack.THEIRS) 0f else size.height)
            if (Build.VERSION.SDK_INT >= 33 && shader != null) drawShockwaveShader(shader, p, origin) else drawShockwaveFallback(p, origin)
        },
    )
}

@RequiresApi(33)
private fun DrawScope.drawShockwaveShader(shader: RuntimeShader, progress: Float, origin: Offset) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("origin", origin.x, origin.y)
    shader.setFloatUniform("progress", progress)
    shader.setFloatUniform("tint", ShockwaveRed.red, ShockwaveRed.green, ShockwaveRed.blue)
    drawRect(brush = ShaderBrush(shader), blendMode = BlendMode.Plus)
}

private fun DrawScope.drawShockwaveFallback(progress: Float, origin: Offset) {
    val radius = progress * size.height * 1.05f
    val width = size.height * 0.08f
    val outer = radius + width
    if (outer <= 0f) return
    val fade = (1f - progress) * (1f - progress)
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                ((radius - width) / outer).coerceAtLeast(0f) to Color.Transparent,
                (radius / outer) to ShockwaveRed.copy(alpha = 0.8f * fade),
                1f to Color.Transparent,
            ),
            center = origin,
            radius = outer,
        ),
        blendMode = BlendMode.Plus,
    )
}
