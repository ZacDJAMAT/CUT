package com.saturne.cut.ui.screens.battle

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/* Annonce d'un acte : la bobine de film qui défile, le titre de l'acte, puis la pellicule qui brûle. */
private val ReelGold = Brush.verticalGradient(listOf(Color(0xFFFFF1B8), BattleColors.Gold, Color(0xFFB5902F)))
private val ReelFlash = Color(0xFFFFF3D6)

/**
 * Annonce d'acte façon projection : un cadre de pellicule éclairé par le projecteur brûle depuis un point, finit en éclat de
 * surexposition, puis le titre de l'acte et la règle qu'il apporte se révèlent entre deux bandes de cinémascope.
 * Un seul [Animatable], lu en phase de rendu seulement : aucune recomposition pendant l'animation.
 */
@Composable
internal fun FilmReelAct(numeral: String, title: String, tagline: String, durationMillis: Int, initialProgress: Float = 0f) {
    val progress = remember { Animatable(initialProgress) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween((durationMillis * (1f - initialProgress)).toInt(), easing = LinearEasing)) }
    val barPx = with(LocalDensity.current) { LocalConfiguration.current.screenHeightDp.dp.toPx() } * REEL_BAR_HEIGHT

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - smootherstep(REEL_EXIT_START, 1f, progress.value) }
            .semantics(mergeDescendants = true) {
                contentDescription = "$numeral, $title. $tagline"
                liveRegion = LiveRegionMode.Polite
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = smootherstep(0f, REEL_FRAME_IN_END, progress.value) }
                .background(Color.Black.copy(alpha = 0.9f))
        )
        ReelFrame(progress, durationMillis)
        CinemaBar(progress, barPx, top = true, Modifier.align(Alignment.TopCenter))
        CinemaBar(progress, barPx, top = false, Modifier.align(Alignment.BottomCenter))
        ReelTitle(progress, numeral, title, tagline)
        // Éclat de surexposition quand la pellicule finit de brûler : l'image blanchit, puis le titre apparaît sur le noir
        Box(
            Modifier.fillMaxSize().drawBehind {
                val flash = bell((progress.value - REEL_FLASH_START) / (REEL_FLASH_END - REEL_FLASH_START)) * 0.9f
                if (flash > 0f) drawRect(ReelFlash, alpha = flash)
            }
        )
    }
}

/** Cadre de pellicule qui brûle : shader léger sur Android 13+, version Canvas dès qu'il n'est pas disponible. */
@Composable
private fun ReelFrame(progress: Animatable<Float, AnimationVector1D>, durationMillis: Int) {
    val frame = Modifier
        .fillMaxWidth(0.84f)
        .aspectRatio(REEL_FRAME_RATIO)
        .graphicsLayer {
            val p = progress.value
            val enter = smootherstep(0f, REEL_FRAME_IN_END, p)
            alpha = enter
            val scale = 1.06f - 0.06f * enter
            scaleX = scale
            scaleY = scale
            // Le film vacille très légèrement dans le couloir du projecteur
            translationX = sin(p * 400f) * 0.5f * density
        }

    if (Build.VERSION.SDK_INT >= 33) {
        val shader = remember { RuntimeShader(FILM_BURN_AGSL) }
        val brush = remember { ShaderBrush(shader) }
        Box(
            frame.drawWithCache {
                onDrawBehind {
                    val p = progress.value
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setFloatUniform("burn", smootherstep(REEL_BURN_START, REEL_BURN_END, p))
                    shader.setFloatUniform("time", p * durationMillis / 1000f)
                    drawRect(brush)
                }
            }
        )
    } else {
        val blobs = remember { burnBlobs() }
        Box(
            frame
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawBehind {
                    val p = progress.value
                    drawFilmBurn(p, smootherstep(REEL_BURN_START, REEL_BURN_END, p), blobs)
                }
        )
    }
}

/** Bande de cinémascope : glisse depuis le bord de l'écran, avec un filet doré sur son côté intérieur. */
@Composable
private fun CinemaBar(progress: Animatable<Float, AnimationVector1D>, barPx: Float, top: Boolean, modifier: Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .fillMaxHeight(REEL_BAR_HEIGHT)
            .graphicsLayer {
                translationY = (1f - smootherstep(0f, REEL_FRAME_IN_END, progress.value)) * barPx * if (top) -1f else 1f
            }
            .background(Color.Black)
            .drawBehind {
                val hairline = 1.5.dp.toPx()
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, BattleColors.Gold.copy(alpha = 0.7f), Color.Transparent)),
                    topLeft = Offset(0f, if (top) size.height - hairline else 0f),
                    size = Size(size.width, hairline),
                )
            },
    )
}

/** Titre de l'acte : numéro, nom, filet doré qui s'étire depuis le centre, puis la règle. Révélation échelonnée. */
@Composable
private fun ReelTitle(progress: Animatable<Float, AnimationVector1D>, numeral: String, title: String, tagline: String) {
    Column(
        Modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            numeral,
            modifier = Modifier.reveal(progress, REEL_NUMERAL_IN_START, REEL_NUMERAL_IN_END),
            color = BattleColors.CinemaChrome,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 10.sp,
            softWrap = false,
        )
        Text(
            title,
            modifier = Modifier.reveal(progress, REEL_TITLE_IN_START, REEL_TITLE_IN_END, scaleFrom = 1.12f),
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 3.sp,
            textAlign = TextAlign.Center,
            softWrap = false,
            style = TextStyle(brush = ReelGold, shadow = Shadow(Color.Black.copy(alpha = 0.7f), Offset(0f, 6f), 14f)),
        )
        Box(
            Modifier
                .width(200.dp)
                .height(2.dp)
                .graphicsLayer { scaleX = smootherstep(REEL_RULE_IN_START, REEL_RULE_IN_END, progress.value) }
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, BattleColors.CinemaChrome, BattleColors.Gold, BattleColors.CinemaChrome, Color.Transparent)
                    )
                )
        )
        Text(
            tagline,
            modifier = Modifier.reveal(progress, REEL_TAGLINE_IN_START, REEL_TAGLINE_IN_END),
            color = BattleColors.OnDark,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Apparition en fondu avec une légère remontée (et un léger zoom si [scaleFrom] > 1), lue en phase de rendu. */
private fun Modifier.reveal(
    progress: Animatable<Float, AnimationVector1D>,
    from: Float,
    to: Float,
    scaleFrom: Float = 1f,
): Modifier = graphicsLayer {
    val e = smootherstep(from, to, progress.value)
    alpha = e
    translationY = (1f - e) * 14f * density
    val scale = scaleFrom + (1f - scaleFrom) * e
    scaleX = scale
    scaleY = scale
}

/** Dessine la pellicule et sa brûlure. Lu en phase de rendu seulement : aucune recomposition pendant l'animation. */
private fun DrawScope.drawFilmBurn(p: Float, burn: Float, blobs: List<BurnBlob>) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val reach = hypot(size.width / 2f, size.height / 2f)

    // Pellicule éclairée par le projecteur, avec un éclat blanc à l'allumage
    drawRect(Brush.radialGradient(listOf(Color(0xFFFFFBEF), Color(0xFFE9C47E)), center, reach))
    drawRect(Color.White, alpha = (1f - p / REEL_FRAME_IN_END).coerceIn(0f, 1f) * 0.8f)

    // Perforations de la pellicule, découpées dans les bandes haute et basse
    val holeW = size.width / 22f
    val holeH = size.height * 0.09f
    for (i in 0 until 10) {
        val x = size.width * (i + 0.5f) / 10f - holeW / 2f
        drawRoundRect(Color.Black, Offset(x, size.height * 0.07f), Size(holeW, holeH), CornerRadius(holeW * 0.3f), blendMode = BlendMode.Clear)
        drawRoundRect(Color.Black, Offset(x, size.height * 0.84f), Size(holeW, holeH), CornerRadius(holeW * 0.3f), blendMode = BlendMode.Clear)
    }

    if (burn <= 0f) return
    val radius = burn * reach * 1.2f
    val flicker = 0.85f + 0.15f * sin(p * 60f)

    // Lueur incandescente qui déborde du trou
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFFFFF3B0), 0.55f to Color(0xFFFFA43A), 0.8f to Color(0xFFD9411C), 1f to Color.Transparent,
            center = center,
            radius = radius * 1.3f,
        ),
        radius = radius * 1.3f,
        center = center,
        alpha = flicker,
    )
    // Bord carbonisé : presque noir, irrégulier grâce aux petits cercles
    for (blob in blobs) {
        val r = radius * 1.15f * blob.r
        drawCircle(BurnChar, radius = r, center = center + Offset(blob.dx, blob.dy) * (radius * 1.15f))
    }
    // Trou : la pellicule est consumée jusqu'au noir de la salle
    drawCircle(Color.Black, radius = radius * 0.4f, center = center, blendMode = BlendMode.Clear)
    for (blob in blobs) {
        drawCircle(Color.Black, radius = radius * blob.r, center = center + Offset(blob.dx, blob.dy) * radius, blendMode = BlendMode.Clear)
    }
}

/** Cercles qui forment le contour irrégulier du trou : positions normalisées, extension maximale de 1. */
private class BurnBlob(val dx: Float, val dy: Float, val r: Float)

private val BurnChar = Color(0xFF120905)
private const val BURN_SEED = 7
private const val BURN_BLOB_COUNT = 11

private fun burnBlobs(): List<BurnBlob> {
    val random = Random(BURN_SEED)
    return List(BURN_BLOB_COUNT) { i ->
        val angle = (i + random.nextFloat() * 0.6f) * 2f * PI.toFloat() / BURN_BLOB_COUNT
        val distance = 0.3f + 0.3f * random.nextFloat()
        val radius = 0.3f + 0.1f * random.nextFloat()
        BurnBlob(cos(angle) * distance, sin(angle) * distance, radius)
    }
}

/** Phases de la bobine, en fraction de sa durée : cadre, brûlure, éclat, révélation du titre, sortie. */
private const val REEL_FRAME_RATIO = 1.6f
private const val REEL_BAR_HEIGHT = 0.1f
// Sur 4,5 s : brûlure finie à 1,5 s, titre et règle entièrement visibles à 2 s, puis tenue jusqu'à la sortie
private const val REEL_FRAME_IN_END = 0.0933f
private const val REEL_BURN_START = 0.0933f
private const val REEL_BURN_END = 0.3333f
private const val REEL_FLASH_START = 0.2800f
private const val REEL_FLASH_END = 0.3889f
private const val REEL_NUMERAL_IN_START = 0.3422f
private const val REEL_NUMERAL_IN_END = 0.3889f
private const val REEL_TITLE_IN_START = 0.3656f
private const val REEL_TITLE_IN_END = 0.4122f
private const val REEL_RULE_IN_START = 0.3889f
private const val REEL_RULE_IN_END = 0.4356f
private const val REEL_TAGLINE_IN_START = 0.4044f
private const val REEL_TAGLINE_IN_END = 0.4444f
private const val REEL_EXIT_START = 0.92f

/**
 * Pellicule projetée qui brûle (Android 13+). Une image chaude avec grain, rayures et perforations ; le front de brûlure part d'un
 * point et avance de façon irrégulière (bruit fractal) : pellicule qui roussit, noircit, puis liséré incandescent blanc → orange → rouge
 * avant le trou, avec quelques braises. Sortie prémultipliée : le trou est transparent et laisse voir le noir de la salle.
 */
private const val FILM_BURN_AGSL = """
uniform float2 size;
uniform float burn;
uniform float time;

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

float fbm(float2 p) {
    float v = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * noise(p);
        p = p * 2.03 + 7.1;
        a *= 0.5;
    }
    return v;
}

half4 main(float2 fragCoord) {
    float aspect = size.x / size.y;
    float2 uv = fragCoord / size;
    float2 q = float2(uv.x * aspect, uv.y);
    float2 c = uv - 0.5;

    // Image projetée : lumière chaude, plus claire au centre
    float vignette = clamp(1.0 - 1.3 * dot(c, c), 0.0, 1.0);
    float3 film = mix(float3(0.78, 0.58, 0.32), float3(1.0, 0.96, 0.85), vignette);

    // Grain, et rayures verticales qui changent à chaque image
    float tick = floor(time * 24.0);
    film += (hash(fragCoord + tick * 17.0) - 0.5) * 0.10;
    float scratch = step(0.993, hash(float2(floor(uv.x * 140.0), floor(time * 12.0))));
    film -= scratch * 0.22;

    // Bandes de perforation en haut et en bas : fond sombre, trous traversés par la lumière
    float edge = min(uv.y, 1.0 - uv.y);
    float band = 1.0 - smoothstep(0.13, 0.15, edge);
    float cell = fract(uv.x * 10.0);
    float hole = smoothstep(0.25, 0.28, cell) * (1.0 - smoothstep(0.72, 0.75, cell))
               * smoothstep(0.03, 0.04, edge) * (1.0 - smoothstep(0.09, 0.10, edge));
    film = mix(film, mix(float3(0.09, 0.065, 0.05), float3(1.0, 0.93, 0.78), hole), band);

    // Front de brûlure : part d'un point, avance de façon irrégulière. Avant le départ, décalé pour ne rien roussir.
    float2 origin = float2(0.30 * aspect, 0.66);
    float front = length(q - origin) * 0.62 + (fbm(q * 3.2 + 3.0) - 0.5) * 0.40 + 0.20;
    float e = burn * 1.4 - front - (1.0 - smoothstep(0.0, 0.1, burn)) * 0.3;

    float scorch = smoothstep(-0.16, 0.0, e);
    float charred = smoothstep(-0.03, 0.03, e);
    float heat = smoothstep(0.02, 0.06, e) * (1.0 - smoothstep(0.07, 0.12, e));
    float gone = smoothstep(0.075, 0.125, e);

    float flicker = 0.8 + 0.2 * noise(q * 18.0 + time * 9.0);
    float3 fire = mix(float3(0.85, 0.20, 0.05), float3(1.0, 0.62, 0.15), smoothstep(0.02, 0.07, e));
    fire = mix(fire, float3(1.0, 0.96, 0.75), smoothstep(0.06, 0.11, e));

    float3 col = film;
    col = mix(col, col * float3(0.55, 0.32, 0.12), scorch * 0.9);
    col = mix(col, float3(0.07, 0.04, 0.02), charred);
    col = mix(col, fire * (1.0 + 0.4 * flicker), heat);

    // Braises qui s'échappent du trou
    float ember = step(0.99, hash(floor(q * 80.0) + floor(time * 14.0)))
                * smoothstep(0.10, 0.20, e) * (1.0 - smoothstep(0.35, 0.50, e));
    col = mix(col, float3(1.0, 0.7, 0.25), ember * gone);

    float alpha = max(1.0 - gone, ember * 0.9);
    col = clamp(col, 0.0, 1.0);
    return half4(half3(col * alpha), half(alpha));
}
"""
