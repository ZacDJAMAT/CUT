package com.saturne.cut.ui.screens.battle.endgame

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Crée un shader AGSL, ou null (Android 12 et moins, ou source refusée par le compilateur) :
 * l'appelant retombe alors sur un dégradé simple, jamais sur un plantage.
 */
internal fun createEndShader(source: String): RuntimeShader? =
    if (Build.VERSION.SDK_INT >= 33) runCatching { RuntimeShader(source) }.getOrNull() else null

/**
 * Fond d'annonce : fin de bobine. Un projecteur vacille et se resserre, grain de pellicule, rayures verticales,
 * vignette qui se ferme. [tint] donne la teinte de la lampe (ambre en victoire, rouge sombre en défaite, gris en égalité).
 */
internal const val REEL_BACKDROP_AGSL = """
uniform float2 size;
uniform float t;
uniform float seconds;
uniform float3 tint;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

half4 main(float2 fc) {
    float2 uv = fc / size;
    float appear = smoothstep(0.0, 0.15, t);

    float2 q = (uv - float2(0.5, 0.46)) * float2(1.0, 1.3);
    float d = length(q);
    float close = mix(0.95, 0.55, smoothstep(0.1, 0.8, t));
    float lamp = 1.0 - smoothstep(0.0, close, d);
    float flick = 0.82 + 0.18 * hash(float2(floor(seconds * 14.0), 1.0));
    float3 col = tint * (0.12 + 0.55 * lamp * lamp) * flick;

    // Grain de pellicule
    float g = hash(floor(fc * 0.7) + floor(seconds * 24.0) * 31.0);
    col += (g - 0.5) * 0.10;

    // Rayures verticales, qui changent à chaque image de la bobine
    float frame = floor(seconds * 9.0);
    for (int i = 0; i < 3; i++) {
        float fi = float(i);
        float x = hash(float2(frame, fi * 7.3));
        float on = step(0.55, hash(float2(frame + fi, 4.1)));
        float w = 0.0012 + 0.0012 * hash(float2(fi, frame));
        col += float3(0.5) * on * (1.0 - smoothstep(0.0, w, abs(uv.x - x))) * 0.35;
    }

    col *= 1.0 - 0.7 * smoothstep(0.3, 1.0, d);
    col = clamp(col, 0.0, 1.0);
    return half4(half3(col * appear), half(appear));
}
"""

@RequiresApi(33)
internal fun DrawScope.drawReelBackdrop(shader: RuntimeShader, brush: ShaderBrush, t: Float, seconds: Float, tint: Color) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("t", t)
    shader.setFloatUniform("seconds", seconds)
    shader.setFloatUniform("tint", tint.red, tint.green, tint.blue)
    drawRect(brush)
}
