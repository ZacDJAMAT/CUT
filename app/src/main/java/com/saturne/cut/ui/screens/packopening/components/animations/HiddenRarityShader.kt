package com.saturne.cut.ui.screens.packopening.components.animations

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.ShaderBrush
import com.saturne.cut.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Shader AGSL d'une carte mythique ou légendaire encore cachée : le dessin du booster (les icônes de cinéma au trait)
 * gravé en chrome. Le fond est un métal sombre balayé de bandes de reflets, les traits des icônes sont un chrome
 * irisé et un biseau qui change d'éclairage quand on tourne le paquet. Le cadrage du dessin et la répartition des
 * couleurs sont tirés au hasard par carte. Volontairement identique pour les deux raretés : rien ne doit permettre
 * de les distinguer avant la révélation.
 */
private const val HIDDEN_RARITY_AGSL = """
uniform shader tex;
uniform float2 texSize;
uniform float2 size;
uniform float2 cardSize;
uniform float corner;
uniform float seconds;
uniform float alpha;
uniform float tilt;
uniform float spillScale;
uniform float seed;

float sdRoundBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

// Couleur du fond du booster (bleu-vert, bordeaux, or) sans les traits, ravivée à pleine luminosité
float3 boosterColor(float2 uv) {
    float2 r = 7.0 / texSize;
    float3 c = float3(tex.eval(uv * texSize).rgb);
    c = max(c, float3(tex.eval((uv + float2(r.x, 0.0)) * texSize).rgb));
    c = max(c, float3(tex.eval((uv - float2(r.x, 0.0)) * texSize).rgb));
    c = max(c, float3(tex.eval((uv + float2(0.0, r.y)) * texSize).rgb));
    c = max(c, float3(tex.eval((uv - float2(0.0, r.y)) * texSize).rgb));
    float mx = max(c.r, max(c.g, c.b));
    c = c / max(mx, 0.05);
    // Un peu plus de contraste entre les teintes pour qu'elles restent lisibles une fois chromées
    float l = dot(c, float3(0.299, 0.587, 0.114));
    return clamp(mix(float3(l), c, 1.35), 0.0, 1.0);
}

// Luminance du dessin du booster en uv normalisé
float artLum(float2 uv) {
    half4 c = tex.eval(uv * texSize);
    return dot(float3(c.rgb), float3(0.299, 0.587, 0.114));
}

half4 main(float2 fc) {
    float2 p = fc - size * 0.5;
    float sd = sdRoundBox(p, cardSize * 0.5, corner);
    float unit = cardSize.x;
    float inside = 1.0 - smoothstep(-1.0, 1.0, sd);
    if (inside <= 0.0) return half4(0.0);

    float s1 = fract(seed * 0.137);
    float s2 = fract(seed * 0.731);
    float s3 = fract(seed * 0.419);
    float s4 = fract(seed * 0.293);
    float s5 = fract(seed * 0.577);
    float s6 = fract(seed * 0.911);

    // Cadrage aléatoire du dessin : zoom, position dans l'image, miroir, léger décalage avec l'inclinaison
    float aspect = (cardSize.x / cardSize.y) / (texSize.x / texSize.y);
    float z = 1.0 + 0.5 * s2;
    float2 win = float2(aspect / z, 1.0 / z);
    float2 cen = mix(win * 0.5, 1.0 - win * 0.5, float2(s5, s4));
    float2 c = p / cardSize;
    if (s6 > 0.5) c.x = -c.x;
    float2 uv = cen + c * win + float2(tilt * 0.012, 0.0);

    // Traits du dessin : zones plus sombres que leur voisinage
    float2 tpx = 2.5 / texSize;
    float l0 = artLum(uv);
    float lb = (artLum(uv + float2(tpx.x, 0.0)) + artLum(uv - float2(tpx.x, 0.0))
              + artLum(uv + float2(0.0, tpx.y)) + artLum(uv - float2(0.0, tpx.y))) * 0.25;
    float m = smoothstep(0.015, 0.11, lb - l0);

    // Biseau gravé : l'éclairage tourne avec l'inclinaison du paquet
    float la = 0.8 + tilt * 1.3;
    float2 d = float2(cos(la), sin(la)) * 2.0 / texSize;
    float e = artLum(uv + d) - artLum(uv - d);

    // Bandes diagonales de reflets, qui glissent quand on tourne la carte
    float ang = (s1 - 0.5) * 1.2;
    float2 q = p / unit;
    q = float2(cos(ang) * q.x - sin(ang) * q.y, sin(ang) * q.x + cos(ang) * q.y);
    float ph = s3 * 6.2832;
    float u = dot(q, float2(-0.57, 0.82));
    float v = dot(q, float2(0.82, 0.57));
    float wob = sin(v * 3.0 + ph) * 0.8;
    float band = 0.5 + 0.5 * sin(u * 9.0 * (0.9 + 0.2 * s4) + ph * 0.5 + wob + tilt * 3.5 + seconds * 0.1);
    band = pow(band, 1.4);

    // Couleurs du booster, qui glissent sur la carte avec l'inclinaison du paquet
    float3 tintCol = boosterColor(uv + float2(tilt * 0.07, 0.0));

    // Fond : chrome teinté des couleurs du booster, avec reflets en bandes et léger dégradé vertical
    float3 metal = tintCol * (0.12 + 0.7 * band) + float3(0.9, 0.92, 1.0) * pow(band, 6.0) * 0.25;
    metal *= 0.85 + 0.3 * (0.5 - c.y);
    // Traits : argent poli qui reprend la teinte du booster
    float3 ink = mix(float3(0.88, 0.90, 0.95), tintCol, 0.45) * (0.45 + 0.9 * band);
    float3 col = mix(metal, ink, m);
    // Arêtes éclairées et ombrées du biseau
    col += float3(0.9, 0.92, 1.0) * clamp(e * 6.0, 0.0, 1.0) * (0.25 + 0.5 * band);
    col -= float3(0.5) * clamp(-e * 6.0, 0.0, 1.0) * 0.25;

    // Bord holographique bien visible : liseré lumineux aux couleurs du booster
    float bw = unit * 0.055;
    float edgeMask = 1.0 - smoothstep(0.0, bw, -sd);
    float eang = atan(p.y, p.x);
    float eBand = 0.5 + 0.5 * sin(u * 16.3 + ph * 0.5 + wob + tilt * 3.5 + seconds * 0.1 + sin(eang * 2.0));
    float3 rimCol = mix(tintCol, float3(1.0), 0.25);
    float rimGlow = 0.5 + 0.5 * eBand;
    col = mix(col, rimCol * rimGlow, edgeMask * 0.85);
    col += rimCol * rimGlow * edgeMask * edgeMask * 0.35;
    // Fine arête blanche sur le contour
    col += float3(1.0) * (1.0 - smoothstep(0.0, 1.6, abs(sd + 0.8))) * 0.55;

    col *= 0.92 + 0.08 * spillScale;
    float dither = fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715)))) - 0.5;
    col = clamp(col + dither / 255.0, 0.0, 1.0);
    float a = inside * alpha;
    return half4(half3(col * a), half(a));
}
"""

@RequiresApi(33)
internal fun shaderBrush(shader: RuntimeShader) = ShaderBrush(shader)

/** Dessin du booster, décodé une seule fois (demi-résolution : le trait reste net sur une carte de 240 dp). */
internal object BoosterArt {
    @Volatile
    private var bitmap: Bitmap? = null
    private val lock = Mutex()

    fun cached(): Bitmap? = bitmap

    suspend fun load(context: Context): Bitmap? = lock.withLock {
        bitmap ?: withContext(Dispatchers.IO) {
            val options = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeResource(context.resources, R.drawable.bg_booster_cinema, options)
        }.also { bitmap = it }
    }
}

/**
 * Décode d'avance le dessin du chrome. Sans ça, la première carte légendaire/mythique affichée après le lancement de l'app
 * montre une plaque unie pendant le décodage (~0,5 s) avant que le chrome n'apparaisse.
 */
suspend fun preloadHiddenRarityArt(context: Context) {
    BoosterArt.load(context.applicationContext)
}

@RequiresApi(33)
internal fun createHiddenRarityShader(art: Bitmap): RuntimeShader? = runCatching {
    RuntimeShader(HIDDEN_RARITY_AGSL).also {
        it.setInputShader("tex", BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
        it.setFloatUniform("texSize", art.width.toFloat(), art.height.toFloat())
    }
}.getOrNull()
