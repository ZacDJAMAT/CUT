package com.saturne.cut.ui.screens.packopening.components.animations

import android.graphics.RuntimeShader
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.saturne.cut.ui.components.battle.mythic.NOISE_AGSL
import com.saturne.cut.ui.screens.packopening.components.sealed.SPOTLIGHT_UNIFORM_COUNT

/**
 * Projecteur de l'ouverture, inspiré du faisceau de l'intro mythique (`PROJECTOR_BEAM_AGSL`) : une lampe juste
 * au-dessus de l'écran, un cône volumétrique au bord doux strié de rayons qui dérivent, de la brume, des poussières
 * dans la lumière, un halo à la lampe et une nappe teintée sur l'ouverture du sachet.
 *
 * Différences : le cône DESCEND de la lampe vers l'ouverture (`rise`) et s'arrête à elle, les stries alternent les deux teintes de rayons
 * de la rareté selon un bruit lent, le centre du faisceau blanchit, et `iridescence` (1 pour le chrome des raretés
 * cachées, identique pour les deux) ajoute une irisation qui dérive. La teinte est ravivée (couleur divisée par sa
 * composante maximale) pour que la rareté se lise d'un coup d'œil ; une couleur sans saturation (commune) reste un
 * gris lumineux plus discret. Sortie prémultipliée (pour `BlendMode.Plus`) et tramée contre les bandes.
 */
internal val PACK_SPOTLIGHT_AGSL = """
uniform float2 lamp;
uniform float2 target;
uniform float halfW;
uniform float time;
uniform float strength;
uniform float rise;
uniform float dp;
uniform float3 core;
uniform float3 glow;
uniform float3 rayA;
uniform float3 rayB;
uniform float iridescence;
""" + NOISE_AGSL + """

float3 vivid(float3 c) {
    float hi = max(max(c.r, c.g), max(c.b, 0.001));
    float lo = min(c.r, min(c.g, c.b));
    float sat = (hi - lo) / hi;
    return c / hi * mix(0.72, 1.0, max(clamp(sat * 2.0, 0.0, 1.0), iridescence));
}

half4 main(float2 fc) {
    float2 axis = target - lamp;
    float len = max(length(axis), 1.0);
    float2 a = axis / len;
    float2 d = fc - lamp;
    float along = dot(d, a) / len;
    float across = d.x * a.y - d.y * a.x;
    float k = clamp(along, 0.0, 1.0);
    float spread = mix(halfW * 0.14, halfW * 1.3, k);
    float u = across / max(spread, 1.0);
    float au = abs(u);

    float cone = exp(-au * au * au * 1.6);
    // Le front descend jusqu'à l'ouverture (along = 1) et s'y arrête : la carte qui sortira n'est jamais éclairée
    float front = 1.0 - smoothstep(rise - 0.25, rise, along);
    float fall = smoothstep(-0.02, 0.08, along) * (1.0 - smoothstep(0.88, 1.0, along)) * front;
    float n1 = vnoise(float2(u * 6.0 + time * 0.20, time * 0.33));
    float n2 = vnoise(float2(u * 15.0 - time * 0.27, time * 0.51 + 7.0));
    float rays = 0.45 + 0.40 * n1 + 0.30 * n2;
    float haze = 0.75 + 0.50 * fbm(fc / (110.0 * dp) + float2(time * 0.03, -time * 0.09));
    float beam = cone * rays * fall * haze * (0.46 - 0.14 * k);

    float3 tint = vivid(glow);
    float3 streak = mix(vivid(rayA), vivid(rayB), smoothstep(0.3, 0.7, vnoise(float2(u * 4.0 + time * 0.15, 3.1))));
    float3 irid = 0.55 + 0.45 * cos(6.2831853 * (u * 0.35 + along * 0.6 - time * 0.22 + float3(0.0, 0.33, 0.67)));
    streak = mix(streak, mix(streak, irid, 0.6), iridescence);
    float3 beamCol = mix(mix(tint, streak, 0.5), core, exp(-u * u * 5.0) * 0.45);

    float lampR = halfW * 0.32;
    float flare = exp(-dot(d, d) / (lampR * lampR)) * 0.9;

    // Nappe plate, posée sur la lèvre de l'ouverture
    float2 q = (fc - target) / float2(halfW * 1.6, halfW * 0.32);
    float pool = exp(-dot(q, q) * 1.8) * 0.55 * smoothstep(0.55, 1.0, rise);
    float3 poolCol = mix(tint, streak, 0.35 + 0.3 * iridescence);

    float dust = 0.0;
    for (int L = 0; L < 2; L++) {
        float fl = float(L);
        float cell = (22.0 + 17.0 * fl) * dp;
        float2 p = fc + float2(sin(time * 0.35 + fl * 2.1) * 9.0 * dp, time * (6.0 + 5.0 * fl) * dp);
        float2 uv = p / cell + fl * 13.7;
        float2 id = floor(uv);
        float2 f = fract(uv);
        float r = hash21(id);
        float r2 = hash21(id + 19.19);
        float2 pos = float2(0.25 + 0.5 * r2, 0.25 + 0.5 * hash21(id + 41.3));
        pos.x += 0.12 * sin(time * (0.5 + r) + r2 * 6.283);
        float dist = length(f - pos) * cell;
        float rad = (0.6 + 1.1 * r2) * dp;
        float twinkle = 0.45 + 0.55 * sin(time * (1.2 + 2.6 * r2) + r * 40.0);
        dust += step(0.70, r) * exp(-(dist * dist) / (rad * rad)) * max(twinkle, 0.0);
    }
    dust *= cone * fall * 0.85;

    float3 col = (beamCol * beam + mix(core, tint, 0.3) * flare + poolCol * pool + mix(core, streak, 0.3) * dust) * strength;
    col += (hash21(fc) - 0.5) / 255.0 * step(0.004, max(col.r, max(col.g, col.b)));
    col = clamp(col, 0.0, 1.0);
    float alpha = max(col.r, max(col.g, col.b));
    return half4(half3(col), half(alpha));
}
"""

/** Position de chaque couleur dans les uniformes de `spotlightUniforms` (`core.rgb, glow.rgb, rayA.rgb, rayB.rgb, iridescence`). */
internal const val SPOT_CORE_OFFSET = 0
internal const val SPOT_GLOW_OFFSET = 3
internal const val SPOT_RAY_A_OFFSET = 6
internal const val SPOT_RAY_B_OFFSET = 9
internal const val SPOT_IRIDESCENCE_OFFSET = 12

/**
 * Shader du projecteur et son pinceau, compilés une fois pour tout l'écran (et non à chaque pack). Les couleurs d'un
 * pack sont posées par [setColors] ; seuls la géométrie et le temps sont mis à jour à chaque image.
 */
@RequiresApi(33)
internal class PackSpotlightShader(private val shader: RuntimeShader) {
    private val brush = ShaderBrush(shader)

    /** Couleurs d'un pack ; les mêmes uniformes donnent exactement la même lumière (mythique et légendaire). */
    fun setColors(uniforms: FloatArray) {
        require(uniforms.size == SPOTLIGHT_UNIFORM_COUNT) { "Uniformes du projecteur : ${uniforms.size} au lieu de $SPOTLIGHT_UNIFORM_COUNT" }
        setColor("core", uniforms, SPOT_CORE_OFFSET)
        setColor("glow", uniforms, SPOT_GLOW_OFFSET)
        setColor("rayA", uniforms, SPOT_RAY_A_OFFSET)
        setColor("rayB", uniforms, SPOT_RAY_B_OFFSET)
        shader.setFloatUniform("iridescence", uniforms[SPOT_IRIDESCENCE_OFFSET])
    }

    private fun setColor(name: String, uniforms: FloatArray, offset: Int) {
        shader.setFloatUniform(name, uniforms[offset], uniforms[offset + 1], uniforms[offset + 2])
    }

    /** Dessine le faisceau sur tout le [DrawScope], en mode additif. */
    fun DrawScope.draw(time: Float, strength: Float, rise: Float, lamp: Offset, target: Offset, halfWidth: Float) {
        shader.setFloatUniform("lamp", lamp.x, lamp.y)
        shader.setFloatUniform("target", target.x, target.y)
        shader.setFloatUniform("halfW", halfWidth)
        shader.setFloatUniform("time", time)
        shader.setFloatUniform("strength", strength.coerceIn(0f, 1f))
        shader.setFloatUniform("rise", rise.coerceIn(0f, 1f))
        shader.setFloatUniform("dp", density)
        drawRect(brush, blendMode = BlendMode.Plus)
    }
}
