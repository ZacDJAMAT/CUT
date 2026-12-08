package com.saturne.cut.ui.components.battle.mythic

/**
 * Shaders AGSL de la présentation d'une mythique (« La Projection », voir MythicIntro.kt). Android 13+ ; en dessous, repli Canvas.
 * Sorties prémultipliées, à dessiner en BlendMode.Plus (de la lumière qui s'ajoute à l'image).
 */

/**
 * Faisceau de projecteur, plein écran : une lampe en [lamp] éclaire la carte centrée en [target] (px), de demi-largeur [halfW].
 * - Cône volumétrique au bord doux, strié de rayons qui dérivent lentement, traversé d'une brume.
 * - Deux couches de poussière qui flottent, visibles seulement dans la lumière.
 * - Halo à la lampe et nappe de lumière [tint] (couleur du camp) derrière la carte.
 * Un léger tramage évite les bandes dans les dégradés sombres.
 */
internal val PROJECTOR_BEAM_AGSL = """
uniform float2 lamp;
uniform float2 target;
uniform float halfW;
uniform float time;
uniform float strength;
uniform float dp;
uniform float3 tint;
""" + NOISE_AGSL + """

half4 main(float2 fc) {
    float2 axis = target - lamp;
    float len = max(length(axis), 1.0);
    float2 a = axis / len;
    float2 d = fc - lamp;
    float along = dot(d, a) / len;
    float across = d.x * a.y - d.y * a.x;
    float k = clamp(along, 0.0, 1.0);
    float spread = mix(halfW * 0.12, halfW * 1.5, k);
    float u = across / max(spread, 1.0);

    float au = abs(u);
    float cone = exp(-au * au * au * 1.7);
    float rays = 0.45
        + 0.40 * vnoise(float2(u * 6.0 + time * 0.20, time * 0.33))
        + 0.30 * vnoise(float2(u * 15.0 - time * 0.27, time * 0.51 + 7.0));
    float fall = smoothstep(-0.02, 0.10, along) * (1.0 - smoothstep(0.80, 1.75, along));
    float haze = 0.75 + 0.50 * fbm(fc / (110.0 * dp) + float2(time * 0.03, -time * 0.09));
    float beam = cone * rays * fall * haze * (0.34 - 0.17 * k);

    float lampR = halfW * 0.30;
    float flare = exp(-dot(d, d) / (lampR * lampR)) * 0.85;

    float2 q = (fc - target) / float2(halfW * 1.75, halfW * 2.35);
    float pool = exp(-dot(q, q) * 2.1) * 0.34;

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

    float3 warm = float3(1.00, 0.91, 0.76);
    float3 col = (warm * (beam + flare + dust) + tint * pool) * strength;
    col += (hash21(fc) - 0.5) / 255.0 * step(0.004, max(col.r, max(col.g, col.b)));
    col = clamp(col, 0.0, 1.0);
    float alpha = max(col.r, max(col.g, col.b));
    return half4(half3(col), half(alpha));
}
"""

/**
 * Reflet holographique d'une carte, dessiné par-dessus son affiche (rectangle de taille [size], px) : une bande de lumière irisée qui traverse la carte
 * en diagonale ([sweep] de −0,4 à 1,4), un filet fin qui la suit, des paillettes qui s'allument à son passage, et la lumière du projecteur sur le haut.
 */
internal val FOIL_SWEEP_AGSL = """
uniform float2 size;
uniform float sweep;
uniform float tilt;
uniform float strength;
""" + NOISE_AGSL + """

half4 main(float2 fc) {
    float2 uv = fc / size;
    float diag = (uv.x + uv.y * 0.55) / 1.55;
    float x = diag - sweep;
    float band = exp(-x * x * 80.0);
    float tx = x - 0.14;
    float thin = exp(-tx * tx * 1400.0) * 0.45;
    float3 irid = 0.5 + 0.5 * cos(6.2831853 * (diag * 1.7 + tilt + float3(0.0, 0.33, 0.67)));
    float2 cell = floor(fc / (size.x * 0.012));
    float sparkle = step(0.982, hash21(cell)) * exp(-x * x * 30.0) * 0.75;
    float3 col = mix(float3(1.0, 0.94, 0.84), irid, 0.5) * (band * 0.34 + thin) + float3(1.0, 0.96, 0.9) * sparkle;
    col += float3(1.0, 0.90, 0.74) * (1.0 - smoothstep(0.0, 0.6, uv.y)) * 0.09;
    col = clamp(col * strength, 0.0, 1.0);
    float alpha = max(col.r, max(col.g, col.b));
    return half4(half3(col), half(alpha));
}
"""
