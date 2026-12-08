package com.saturne.cut.ui.components.battle.board

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.rememberEffectTime
import com.saturne.cut.ui.components.battle.rememberMotionEnabled

private val GlowPink = Color(0xFFF2599A)
private val GlowBlue = Color(0xFF2673FF)

/**
 * Fond de l'écran de combat, dessiné derrière le plateau : deux projecteurs de cinéma ciblés (faisceau bleu qui monte
 * du bas, faisceau rosé qui descend du haut), dont l'intensité varie par à-coups lents. Passage de shader léger (API 33+).
 * La fumée est dessinée à part, par-dessus le plateau (voir [BattleSmoke]).
 * En dessous d'Android 13, ou sans animation (« réduire les animations »), le fond est un simple dégradé rose / bleu figé.
 */
@Composable
internal fun BattleBackdrop(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT < 33) {
        Box(modifier.drawWithCache {
            val brush = Brush.verticalGradient(
                0f to GlowPink.copy(alpha = 0.22f),
                0.4f to Color.Transparent,
                0.6f to Color.Transparent,
                1f to GlowBlue.copy(alpha = 0.22f),
            )
            onDrawBehind { drawRect(brush) }
        })
        return
    }

    val motion = rememberMotionEnabled()
    val time by rememberEffectTime()
    val shader = remember { RuntimeShader(BACKDROP_AGSL) }
    val brush = remember { ShaderBrush(shader) }

    Box(
        modifier.drawWithCache {
            onDrawBehind {
                shader.setFloatUniform("size", size.width, size.height)
                shader.setFloatUniform("ink", BattleColors.Ink.red, BattleColors.Ink.green, BattleColors.Ink.blue)
                // Lu uniquement en phase de dessin : pas de recomposition à chaque frame. Sans animation : image figée.
                shader.setFloatUniform("time", if (motion) time + 20f else 20f)
                drawRect(brush)
            }
        }
    )
}

private const val BACKDROP_AGSL = """
uniform float2 size;
uniform float time;
uniform float3 ink;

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

// Faisceau de projecteur : part de src, va dans la direction dir, s'élargit avec la distance et s'éteint en route.
float beam(float2 p, float2 src, float2 dir, float spread) {
    float2 d = p - src;
    float s = dot(d, dir);
    float x = dot(d, float2(-dir.y, dir.x));
    float w = 0.07 + spread * max(s, 0.0);
    return smoothstep(0.0, 0.12, s) * exp(-(x * x) / (w * w)) * exp(-s * 1.3);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / size;
    float aspect = size.x / size.y;
    float2 p = float2(uv.x * aspect, uv.y);

    float3 pink = float3(0.95, 0.35, 0.60);
    float3 blue = float3(0.15, 0.45, 1.0);

    // Projecteurs : un bleu qui monte du bas, un rosé qui descend du haut, légèrement inclinés et qui balancent
    float angB = 0.14 * sin(time * 0.12);
    float angP = 0.14 * sin(time * 0.10 + 2.0);
    float2 dirB = float2(sin(angB), -cos(angB));
    float2 dirP = float2(sin(angP), cos(angP));
    float beamB = beam(p, float2(0.5 * aspect + 0.12 * sin(time * 0.09), 1.2), dirB, 0.30);
    float beamP = beam(p, float2(0.5 * aspect + 0.12 * cos(time * 0.08), -0.2), dirP, 0.30);

    // Intensité qui varie par moments, comme une lumière qui passe à travers de la brume : jamais éteinte, jamais fixe
    float gateB = smoothstep(0.3, 0.7, noise(float2(time * 0.08, 3.0)));
    float gateP = smoothstep(0.3, 0.7, noise(float2(time * 0.07, 9.0)));
    float passB = 0.35 + 0.65 * gateB;
    float passP = 0.35 + 0.65 * gateP;

    float3 col = ink
               + blue * beamB * (0.10 + 0.65 * passB)
               + pink * beamP * (0.10 + 0.55 * passP);

    // Léger grain pour éviter les bandes dans les dégradés sombres
    col += (hash(fragCoord) - 0.5) / 255.0;
    return half4(half3(col), 1.0);
}
"""
