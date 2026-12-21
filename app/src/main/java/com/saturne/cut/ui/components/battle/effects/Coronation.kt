package com.saturne.cut.ui.components.battle.effects

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.mythic.NOISE_AGSL

/*
 * Révélation d'une légendaire, « le Sacre » : la carte s'élève, claque sur son siège, puis un anneau couronne doré traverse
 * l'écran en traînant une lueur dorée, et allume quelques étoiles. L'anneau et les étoiles sont un shader plein écran ([CROWN_WAVE_AGSL],
 * dessiné par l'overlay des ondes) ; la carte elle-même ne fait que s'élever, flasher et prendre un reflet.
 */

/** Animation de la carte : élévation, claquement, flash et reflet. */
internal const val CROWN_CARD_MILLIS = 1200
/** Instant du claquement : l'anneau part, l'écran tremble. */
internal const val CROWN_IMPACT_MILLIS = 250
/** Trajet de l'anneau, du claquement au coin le plus éloigné. */
internal const val CROWN_RING_MILLIS = 800
/** Vie de l'effet plein écran, dernières étoiles comprises. */
internal const val CROWN_WAVE_MILLIS = 1600

private val Gold = Color(0xFFFFC94A)
private val PaleGold = Color(0xFFFFEDB0)

/** Avancement (0 à 1) de [ms] entre [from] et [from] + [length]. */
private fun phase(ms: Float, from: Int, length: Int): Float = ((ms - from) / length).coerceIn(0f, 1f)

/** Taille de la carte à l'avancement [t] : élévation (1,2), claquement (0,94), puis repos. */
internal fun crownScale(t: Float): Float {
    val ms = t * CROWN_CARD_MILLIS
    val slam = CROWN_IMPACT_MILLIS - 60
    return when {
        ms < slam -> { val rest = 1f - ms / slam; 1f + 0.2f * (1f - rest * rest) }
        ms < CROWN_IMPACT_MILLIS -> 1.2f - 0.26f * phase(ms, slam, 60)
        else -> { val rest = 1f - phase(ms, CROWN_IMPACT_MILLIS, 220); 1f - 0.06f * rest * rest }
    }
}

/** Sur la carte : l'éclat doré du claquement. */
internal fun DrawScope.drawCrownFlash(t: Float, corner: Dp) {
    val ms = t * CROWN_CARD_MILLIS
    if (ms < CROWN_IMPACT_MILLIS) return
    val fade = 1f - phase(ms, CROWN_IMPACT_MILLIS, 250)
    if (fade > 0f) drawRoundRect(PaleGold.copy(alpha = 0.85f * fade * fade), cornerRadius = CornerRadius(corner.toPx()), size = size)
}

/** Sur l'affiche (à découper aux coins de la carte) : un reflet en biais qui la balaie une fois. */
internal fun DrawScope.drawCrownSheen(t: Float) {
    val p = phase(t * CROWN_CARD_MILLIS, 550, 500)
    if (p <= 0f || p >= 1f) return
    val x = size.width * (-1f + 3f * p)
    drawRect(
        Brush.linearGradient(
            listOf(Color.Transparent, PaleGold.copy(alpha = 0.55f), Color.Transparent),
            start = Offset(x - size.width * 0.35f, 0f), end = Offset(x + size.width * 0.35f, size.width * 0.35f),
        ),
        blendMode = BlendMode.Plus,
    )
}

/** Repli sans shader (Android 12 et moins) : un simple anneau d'or qui part de la carte. */
internal fun DrawScope.drawCrownFallback(t: Float) {
    val p = phase(t * CROWN_CARD_MILLIS, CROWN_IMPACT_MILLIS, CROWN_RING_MILLIS)
    if (p <= 0f || p >= 1f) return
    val ease = 1f - (1f - p) * (1f - p) * (1f - p)
    val radius = size.maxDimension * (0.5f + 2.5f * ease)
    drawCircle(Gold.copy(alpha = 0.45f * (1f - p)), radius, style = Stroke(10.dp.toPx()), blendMode = BlendMode.Plus)
    drawCircle(PaleGold.copy(alpha = 1f - p), radius, style = Stroke(2.5.dp.toPx()))
}

/**
 * Anneau couronne, traînée dorée et étoiles, plein écran. origin = centre de la carte (px), cardR = sa demi-hauteur (toutes les
 * tailles en découlent), time en secondes, maxR = distance au coin le plus éloigné.
 * - Avant le claquement : le plateau s'assombrit autour de la carte.
 * - Anneau : un trait clair, un second plus fin derrière, des pointes de couronne vers l'avant.
 * - Traînée : la lueur dorée qui émane de l'anneau, en filets rayonnants, et s'éteint vers le centre.
 * - Étoiles : peu nombreuses, chacune s'allume quand l'anneau passe sur elle, scintille une fois et descend un peu ;
 *   quelques-unes s'allument ensuite autour de la carte, pour ramener l'œil sur elle.
 * Sortie prémultipliée.
 */
internal val CROWN_WAVE_AGSL = """
uniform float2 origin;
uniform float cardR;
uniform float time;
uniform float maxR;
""" + NOISE_AGSL + """

const float IMPACT = ${CROWN_IMPACT_MILLIS / 1000f};
const float RING = ${CROWN_RING_MILLIS / 1000f};
const float STAR_LIFE = 0.55;

// Étoile à quatre branches effilées et son halo, o = écart au centre de l'étoile
float star(float2 o, float arm) {
    float2 a = abs(o);
    float rays = exp(-a.x / (arm * 0.09) - a.y / (arm * 0.55)) + exp(-a.y / (arm * 0.09) - a.x / (arm * 0.55));
    float heart = exp(-dot(o, o) / (arm * arm * 0.035));
    float halo = exp(-dot(o, o) / (arm * arm * 0.4)) * 0.25;
    return rays + heart + halo;
}

half4 main(float2 fc) {
    float2 d = fc - origin;
    float r = length(d) + 0.001;
    float angle = atan(d.y, d.x);
    float since = time - IMPACT;
    float q = clamp(since / RING, 0.0, 1.0);
    // L'anneau part du bord de la carte, pas de son centre : elle reste visible au claquement
    float R = mix(cardR * 1.15, maxR, 1.0 - pow(1.0 - q, 3.0));
    float w = cardR * 0.15;
    float x = r - R;

    float dim = 0.4 * smoothstep(0.0, 0.2, time) * (1.0 - smoothstep(IMPACT + 0.1, 0.9, time))
        * smoothstep(cardR * 0.9, cardR * 2.2, r);

    float bloom = since < 0.0 ? 0.0 : exp(-(r * r) / (cardR * cardR * 5.0)) * exp(-since / 0.16) * 0.6;

    float ring = 0.0;
    float core = 0.0;
    float glow = 0.0;
    if (since > 0.0 && q < 1.0) {
        float fade = 1.0 - smoothstep(0.65, 1.0, q);
        core = exp(-pow(x / (w * 0.45), 2.0));
        float second = exp(-pow((x + w * 2.4) / (w * 0.25), 2.0)) * 0.6;
        // Couronne : 24 pointes, une sur deux plus haute
        float a = angle / 6.2831853 * 24.0;
        float tip = 1.0 - abs(fract(a) - 0.5) * 2.0;
        float height = w * (mod(floor(a), 2.0) < 1.0 ? 4.5 : 2.4) * pow(tip, 3.0);
        float crown = x > 0.0 ? (1.0 - smoothstep(height * 0.5, height + 1.0, x)) * step(1.0, height) : 0.0;
        float shimmer = 0.85 + 0.15 * sin(angle * 8.0 + time * 14.0);
        ring = clamp(core + second + crown * 0.8, 0.0, 1.0) * fade * shimmer;
        core *= fade;

        // Traînée : lueur serrée contre l'anneau, puis longue queue en filets (bruit sur la direction : aucune couture)
        float streak = 0.55 + 0.9 * vnoise(d / r * 16.0 + float2(time * 1.5, 0.0));
        float tail = x < 0.0 ? exp(x / (cardR * 1.5)) * streak : exp(-x / (w * 1.8)) * 0.6;
        float close = exp(-pow(x / (w * 2.2), 2.0));
        glow = clamp(tail * 0.6 + close * 0.45, 0.0, 1.0) * fade * smoothstep(cardR * 0.9, cardR * 2.2, r);
    }

    float stars = 0.0;
    if (since > 0.0) {
        float start = cardR * 1.15;
        // Sur le passage de l'anneau : réparties à l'angle d'or, allumées à l'instant où il les atteint
        for (int i = 0; i < 18; i++) {
            float fi = float(i);
            float rnd = hash21(float2(fi, 4.2));
            float a = fi * 2.3999632;
            float rs = mix(cardR * 2.0, max(maxR * 0.7, cardR * 2.5), (fi + rnd) / 18.0);
            float reached = 1.0 - pow(1.0 - clamp((rs - start) / (maxR - start), 0.0, 1.0), 1.0 / 3.0);
            float age = since - reached * RING;
            if (age > 0.0 && age < STAR_LIFE) {
                float life = sin(age / STAR_LIFE * 3.14159265);
                float2 o = d - float2(cos(a), sin(a)) * rs - float2(0.0, age * cardR * 0.5);
                stars += star(o, cardR * (0.14 + 0.14 * rnd)) * life;
            }
        }
        // Autour de la carte : cinq étoiles qui s'allument l'une après l'autre
        for (int i = 0; i < 5; i++) {
            float fi = float(i);
            float age = since - 0.3 - fi * 0.12;
            if (age > 0.0 && age < STAR_LIFE) {
                float life = sin(age / STAR_LIFE * 3.14159265);
                float a = fi * 2.5132741 - 1.9;
                float2 o = d - float2(cos(a) * 1.05, sin(a) * 1.25) * cardR - float2(0.0, age * cardR * 0.35);
                stars += star(o, cardR * (0.2 + 0.06 * mod(fi, 2.0))) * life;
            }
        }
        stars = clamp(stars, 0.0, 1.0);
    }

    float3 deep = float3(0.85, 0.55, 0.12);
    float3 gold = float3(1.00, 0.79, 0.29);
    float3 pale = float3(1.00, 0.94, 0.74);
    float3 ringCol = mix(mix(deep, gold, smoothstep(0.1, 0.5, ring)), pale, core);

    // La traînée a moins d'alpha que de couleur : elle éclaire le plateau au lieu de le voiler
    float3 rgb = ringCol * ring + mix(deep, gold, glow) * glow * 0.85 * (1.0 - ring)
        + pale * bloom * 0.8 + mix(gold, pale, stars) * stars;
    float alpha = clamp(dim + ring * 0.85 + glow * 0.4 + bloom * 0.6 + stars * 0.8, 0.0, 1.0);
    return half4(half3(rgb), half(alpha));
}
"""
