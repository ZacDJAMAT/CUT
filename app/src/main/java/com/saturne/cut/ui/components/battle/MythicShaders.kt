package com.saturne.cut.ui.components.battle

import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.compose.ui.graphics.ShaderBrush

/**
 * Shaders AGSL des cartes mythiques (Android 13+ ; en dessous, l'aura et l'embrasement retombent sur un dessin Canvas).
 * Tout est en rouge rubis, du carmin sombre au rouge-orangé, avec un cœur clair seulement aux endroits les plus chauds.
 */

/** Crée un shader AGSL, ou null (Android 12 et moins, ou source refusée par le compilateur) : l'appelant retombe sur son repli. */
internal fun createMythicShader(source: String): RuntimeShader? =
    if (Build.VERSION.SDK_INT >= 33) {
        runCatching { RuntimeShader(source) }
            .onFailure { Log.w(TAG, "Shader AGSL refusé, repli Canvas", it) }
            .getOrNull()
    } else null

private const val TAG = "MythicShaders"

/** Pinceau d'un shader créé par [createMythicShader], ou null s'il n'y en a pas. */
internal fun createMythicBrush(shader: RuntimeShader?): ShaderBrush? =
    if (Build.VERSION.SDK_INT >= 33 && shader != null) ShaderBrush(shader) else null

/** Bruit de valeur et mouvement brownien fractionnaire, communs aux shaders de flammes. */
private const val NOISE_AGSL = """
float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * vnoise(p);
        p = p * 2.03 + float2(1.7, 9.2);
        a *= 0.5;
    }
    return v;
}
"""

/**
 * Aura de flammes autour d'une carte, dessinée DERRIÈRE elle. Le rectangle dessiné déborde de la carte (surtout vers le haut).
 * - card : (x0, y0, x1, y1) de la carte dans ce rectangle, en px ; corner : rayon de ses coins.
 * - Les langues de feu montent : bruit fractal qui défile vers le haut, cisaillé par une onde lente, plus haut sur le bord
 *   supérieur que sur les côtés, et plus dense au pied de la carte.
 * - Rampe de couleur du carmin au rouge-orangé, cœur clair aux points les plus chauds ; lueur diffuse autour.
 * À dessiner en BlendMode.Plus (sortie prémultipliée).
 */
internal val FLAME_AURA_AGSL = """
uniform float4 card;
uniform float corner;
uniform float time;
uniform float seed;
uniform float strength;
""" + NOISE_AGSL + """

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fc) {
    float2 c = float2((card.x + card.z) * 0.5, (card.y + card.w) * 0.5);
    float2 hs = float2(card.z - card.x, card.w - card.y) * 0.5;
    float h = hs.y * 2.0;
    float2 p = fc - c;
    float d = sdRoundBox(p, hs, corner);
    float outside = max(d, 0.0) / h;

    // Direction qui s'éloigne de la carte : les flammes sont plus hautes vers le haut que sur les côtés ou en bas
    float2 nearest = clamp(p, -hs + float2(corner), hs - float2(corner));
    float2 dir = normalize(p - nearest + float2(0.0001, 0.0001));
    float up = clamp(0.5 - 0.5 * dir.y, 0.0, 1.0);
    float reach = mix(0.06, 0.2, up);

    // Bruit qui défile vers le haut, cisaillé : les langues ondulent au lieu de monter droit
    float2 q = float2(p.x / h * 3.2 + seed * 7.0, p.y / h * 2.6 + time * 1.55);
    q.x += sin(q.y * 1.7 + time * 1.3 + seed) * 0.35;
    float n1 = fbm(q);
    float n2 = fbm(q * 1.9 + float2(5.2, -time * 0.9));
    float shape = n1 * 0.65 + n2 * 0.45;

    // Les flammes s'amincissent en s'éloignant du bord de la carte
    float fall = outside / reach;
    float heat = clamp((shape * 1.35 - fall * 1.05) * 1.6, 0.0, 1.4);

    // Plus dense et plus chaud au pied de la carte
    float bottom = smoothstep(-0.1, 0.5, p.y / h);
    heat += bottom * 0.25 * (1.0 - clamp(fall, 0.0, 1.0));
    float flicker = 0.9 + 0.1 * sin(time * 9.0 + seed * 13.0) + 0.05 * sin(time * 23.0 + seed);
    // Mask : la flamme et sa lueur s'éteignent avant les bords du rectangle dessiné, sinon il apparaît en carré rouge
    heat *= (1.0 - smoothstep(reach * 0.6, reach, outside)) * flicker * strength;

    float3 deep = float3(0.30, 0.01, 0.02);
    float3 red = float3(0.93, 0.09, 0.05);
    float3 orange = float3(1.00, 0.38, 0.08);
    float3 hot = float3(1.00, 0.78, 0.50);
    float3 col = mix(deep, red, smoothstep(0.08, 0.5, heat));
    col = mix(col, orange, smoothstep(0.55, 0.95, heat));
    col = mix(col, hot, smoothstep(1.0, 1.35, heat));
    float alpha = smoothstep(0.04, 0.55, heat);

    // Lueur diffuse autour de la carte
    float glow = exp(-outside * outside / 0.02) * 0.30 * strength * (1.0 - smoothstep(0.1, 0.115, outside));
    col = col * alpha + float3(0.85, 0.07, 0.04) * glow;
    float a = clamp(alpha + glow, 0.0, 1.0);
    return half4(half3(col), half(a));
}
"""

/**
 * Braises qui montent le long de la carte, dessinées DEVANT elle. Trois couches de particules (grosses et lentes devant,
 * fines et rapides derrière) : chaque cellule d'une grille qui défile vers le haut porte, ou non, une braise qui dérive,
 * scintille, rougit puis s'éteint à mesure qu'elle prend de la hauteur. Mêmes paramètres que [FLAME_AURA_AGSL].
 */
internal val EMBER_AURA_AGSL = """
uniform float4 card;
uniform float time;
uniform float seed;
uniform float strength;

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float2 hash22(float2 p) {
    float n = hash21(p);
    return float2(n, hash21(p + n + 17.0));
}

half4 main(float2 fc) {
    float2 c = float2((card.x + card.z) * 0.5, (card.y + card.w) * 0.5);
    float2 hs = float2(card.z - card.x, card.w - card.y) * 0.5;
    float h = hs.y * 2.0;
    float3 acc = float3(0.0);
    float accA = 0.0;

    float aboveBottom = (card.w - fc.y) / h;
    float life = 1.0 - smoothstep(0.4, 1.2, aboveBottom);
    float below = smoothstep(0.3, 0.6, aboveBottom);
    float dx = max(abs(fc.x - c.x) - hs.x, 0.0) / h;
    float nearCard = 1.0 - smoothstep(0.05, 0.4, dx);
    float visible = life * below * nearCard * strength;

    for (int L = 0; L < 3; L++) {
        float fl = float(L);
        float cell = h * (0.17 - 0.035 * fl);
        float speed = h * (0.14 + 0.06 * fl);
        float2 uv = float2(fc.x + seed * 91.0 + fl * 37.0, fc.y + time * speed) / cell;
        float2 id = floor(uv);
        float2 f = fract(uv);
        float2 r = hash22(id + float2(fl * 11.3, seed));
        float2 r2 = hash22(id * 1.7 + float2(9.1, fl * 4.3));
        float present = step(0.78, r.x);
        float2 pos = float2(0.2 + 0.6 * r2.x, 0.2 + 0.6 * r2.y);
        pos.x += 0.16 * sin(time * (1.4 + 2.0 * r2.y) + r2.x * 6.283);
        float dist = length(f - pos);
        float rad = 0.05 + 0.035 * r.y;
        float core = 1.0 - smoothstep(rad * 0.25, rad, dist);
        float halo = exp(-dist * dist / (rad * rad * 7.0)) * 0.35;
        float tw = 0.55 + 0.45 * sin(time * (6.0 + 8.0 * r.y) + r.x * 40.0);
        float k = present * (core + halo) * tw * visible;
        float3 warm = mix(float3(1.0, 0.62, 0.22), float3(0.90, 0.10, 0.04), 1.0 - life);
        acc += warm * k + float3(1.0, 0.92, 0.75) * core * present * tw * visible * 0.35;
        accA = max(accA, k);
    }
    return half4(half3(acc), half(clamp(accA, 0.0, 1.0)));
}
"""

/**
 * Onde de choc enflammée, plein écran, centrée sur la carte révélée (origin, px). progress de 0 à 1, maxR = portée en px.
 * - Un front de feu au bord déchiqueté (bruit périodique en fonction de l'angle, donc sans couture) avance en ralentissant ;
 *   des langues de feu jaillissent en avant et un voile de flammes turbulentes traîne derrière, emporté vers l'extérieur.
 * - Derrière le front : de la fumée sombre et rougeâtre qui assombrit l'image (le feu, lui, s'ajoute à la lumière).
 * - Une gerbe de braises en traînées radiales voyage avec le front ; un éclat de lumière part du centre au tout début.
 * Sortie prémultipliée : la couleur peut dépasser l'alpha, ce qui éclaircit l'image dessous.
 */
internal val IGNITE_BLAST_AGSL = """
uniform float2 origin;
uniform float progress;
uniform float time;
uniform float maxR;
""" + NOISE_AGSL + """

half4 main(float2 fc) {
    float2 d = fc - origin;
    float r = length(d) + 0.001;
    float2 dir = d / r;
    float p = progress;
    float ease = 1.0 - pow(1.0 - p, 3.0);
    float R = ease * maxR;
    float w = mix(0.13, 0.06, p) * maxR + 10.0;
    float fade = smoothstep(0.0, 0.05, p) * (1.0 - smoothstep(0.55, 1.0, p));

    // Coordonnées de bruit périodiques en fonction de l'angle : aucune couture
    float2 cs = dir * 2.2;
    float rr = r * 0.006;
    float ragged = fbm(cs * 1.4 + float2(time * 0.8 + rr, rr - time * 1.1));
    float x = (r - (R + (ragged - 0.5) * w * 1.7)) / w;

    float front = exp(-x * x * 2.2);
    float behind = smoothstep(-3.4, 0.0, x) * (1.0 - smoothstep(0.0, 0.55, x));
    float turb = fbm(cs * 2.0 + float2(rr, rr * 0.6 - time * 2.4));
    float flames = behind * smoothstep(0.30, 0.80, turb + 0.5 * behind);
    float heat = front * 1.25 + flames * 0.85;

    float3 deep = float3(0.35, 0.02, 0.02);
    float3 red = float3(0.95, 0.10, 0.04);
    float3 orange = float3(1.00, 0.42, 0.08);
    float3 hot = float3(1.00, 0.82, 0.55);
    float3 col = mix(deep, red, smoothstep(0.1, 0.45, heat));
    col = mix(col, orange, smoothstep(0.45, 0.85, heat));
    col = mix(col, hot, smoothstep(0.95, 1.35, heat));
    float fireA = clamp(heat * 0.95, 0.0, 1.0) * fade;

    // Fumée sombre derrière le front
    float smoke = smoothstep(-4.5, -0.8, x) * (1.0 - smoothstep(-0.8, 0.2, x)) * (0.55 + 0.45 * turb);
    float smokeA = smoke * 0.5 * fade;

    // Éclat de lumière au centre, tout au début
    float bloomT = exp(-pow(p / 0.16, 2.0));
    float bloom = exp(-(r * r) / (maxR * maxR * 0.02)) * bloomT;

    // Braises en traînées radiales qui voyagent avec le front
    float binsF = 56.0;
    float a01 = atan(d.y, d.x) / 6.2831853 + 0.5;
    float cellA = a01 * binsF;
    float id = floor(cellA);
    float fa = fract(cellA);
    float sparkAcc = 0.0;
    for (int k = 0; k < 2; k++) {
        float kf = float(k);
        float rnd1 = hash21(float2(id, kf * 3.1 + 1.0));
        float rnd2 = hash21(float2(id + 17.0, kf * 5.7 + 2.0));
        float rnd3 = hash21(float2(id + 31.0, kf * 9.3 + 4.0));
        float rs = R * (0.35 + 0.62 * rnd1) * (1.0 + 0.1 * kf);
        float tang = (fa - (0.2 + 0.6 * rnd2)) * (6.2831853 * r / binsF);
        float rad = r - rs;
        float len = 14.0 + 26.0 * rnd3;
        float tail = mix(4.0, len, step(rad, 0.0));
        float s = exp(-(rad * rad) / (tail * tail)) * exp(-(tang * tang) / 5.0);
        float tw = 0.6 + 0.4 * sin(time * (10.0 + 14.0 * rnd2) + rnd1 * 30.0);
        sparkAcc += s * tw * step(0.5, rnd3);
    }
    float sparkFade = 1.0 - smoothstep(0.35, 1.0, p);
    float spark = sparkAcc * sparkFade;

    float3 rgb = col * fireA * 1.3
        + float3(0.04, 0.0, 0.0) * smokeA * (1.0 - fireA)
        + float3(1.0, 0.60, 0.28) * spark * 1.2
        + float3(1.0, 0.50, 0.30) * bloom * 0.9;
    float a = clamp(fireA + smokeA * (1.0 - fireA) + spark + bloom * 0.7, 0.0, 1.0);
    return half4(half3(rgb), half(a));
}
"""

/**
 * Réfraction de l'image au passage de l'onde de choc (à appliquer en RenderEffect sur le plateau) : l'anneau déforme
 * ce qu'il traverse comme une onde de chaleur, avec une légère séparation des couleurs sur ses bords.
 */
internal const val HEAT_REFRACT_AGSL = """
uniform shader content;
uniform float2 origin;
uniform float R;
uniform float w;
uniform float amp;

half4 main(float2 fc) {
    float2 d = fc - origin;
    float r = length(d) + 0.001;
    float x = (r - R) / w;
    float ring = exp(-x * x);
    float2 off = (d / r) * ring * amp;
    half4 base = content.eval(fc - off);
    half4 cr = content.eval(fc - off * 1.25);
    half4 cb = content.eval(fc - off * 0.75);
    return half4(cr.r, base.g, cb.b, base.a);
}
"""
