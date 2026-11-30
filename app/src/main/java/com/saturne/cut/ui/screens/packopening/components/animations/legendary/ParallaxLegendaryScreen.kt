package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import kotlin.math.max

private val Gold = Color(0xFFFFC94D)

/** Fond sombre de l'ouverture de boosters : celui affiché sans image, et sous l'image quand elle est là. */
private val PackBackground = Color(0xFF0A090F)

/** Opacité de l'image de backdrop : plus elle est basse, plus l'image est assombrie par le fond sombre. */
private const val BACKDROP_ALPHA = 0.7f

/** Durée du fondu d'apparition de l'image une fois chargée. */
const val BACKDROP_FADE_IN_MS = 1000

/**
 * AGSL : ondulation thermique / réfraction légère. `content` est l'image déjà dessinée dans le layer.
 * `amplitude` est en pixels.
 */
private const val HAZE_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float time;
uniform float amplitude;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float2 wobble = float2(
        sin(uv.y * 18.0 + time * 1.6) + 0.5 * sin(uv.y * 41.0 - time * 1.1),
        cos(uv.x * 14.0 + time * 1.3) + 0.5 * cos(uv.x * 37.0 + time * 0.9)
    );
    return content.eval(fragCoord + wobble * amplitude);
}
"""

/**
 * Fond de l'écran de la pile pour une légendaire : image du backdrop floutée en parallaxe gyroscopique,
 * qui apparaît en fondu une fois chargée, assombrie par la vignette et le halo.
 * Sans URL, rien n'est dessiné : le fond sombre de l'ouverture de boosters reste visible.
 *
 * @param backdropUrl URL du backdrop 16:9 / 21:9 (null → rien).
 * @param parallax état d'orientation ; par défaut lié au cycle de vie de l'écran (écouté seulement quand le fond est affiché).
 * @param tint couleur du halo diffus.
 * @param heatHaze ondulation de l'image, à couper quand les animations sont réduites.
 */
@Composable
fun LegendaryBackdrop(
    backdropUrl: String?,
    modifier: Modifier = Modifier,
    parallax: GyroscopeParallaxState = rememberGyroscopeParallax(),
    tint: Color = Gold,
    heatHaze: Boolean = true,
) {
    if (backdropUrl == null) return
    Box(modifier = modifier.fillMaxSize()) {
        ParallaxBlurredBackground(backdropUrl = backdropUrl, parallax = parallax, heatHaze = heatHaze)
        CinematicOverlay(tint)
    }
}

/**
 * Backdrop surdimensionné, flouté et animé par le gyroscope.
 *
 * Le capteur n'est lu que dans les lambdas `graphicsLayer` : aucune recomposition à 60/120 fps.
 * Structure : un layer extérieur (scale + translation, très bon marché) contient un layer intérieur
 * porteur du RenderEffect (flou + haze) ; la translation ne ré-exécute donc jamais le flou.
 */
@Composable
fun ParallaxBlurredBackground(
    backdropUrl: String?,
    parallax: GyroscopeParallaxState,
    modifier: Modifier = Modifier,
    overscan: Float = 1.15f,
    maxOffset: Dp = 40.dp,
    blurRadius: Dp = 10.dp,
    heatHaze: Boolean = true,
) {
    val density = LocalDensity.current
    val maxOffsetPx = with(density) { maxOffset.toPx() }
    val blurPx = with(density) { blurRadius.toPx() }
    val hazePx = with(density) { 3.dp.toPx() }
    val inspection = LocalInspectionMode.current

    // Fondu d'apparition : l'image passe de 0 à BACKDROP_ALPHA une fois chargée, au lieu de surgir d'un coup.
    val loaded = remember(backdropUrl) { mutableStateOf(false) }
    val fade = animateFloatAsState(
        targetValue = if (loaded.value) BACKDROP_ALPHA else 0f,
        animationSpec = tween(BACKDROP_FADE_IN_MS, easing = FastOutSlowInEasing),
        label = "backdropFadeIn",
    )

    val shader = remember(heatHaze) {
        if (heatHaze && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(HAZE_AGSL) else null
    }
    // Temps du shader : lu uniquement dans le graphicsLayer intérieur → invalidation de layer, pas de recomposition.
    val time = remember { mutableFloatStateOf(0f) }
    if (shader != null) {
        LaunchedEffect(shader) {
            val start = withFrameNanos { it }
            while (true) time.floatValue = (withFrameNanos { it } - start) / 1_000_000_000f
        }
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = overscan
                    scaleY = overscan
                    // Marge disponible de chaque côté grâce au scale : on ne la dépasse jamais (pas de bords noirs).
                    val limitX = size.width * (overscan - 1f) / 2f
                    val limitY = size.height * (overscan - 1f) / 2f
                    translationX = (parallax.roll * maxOffsetPx).coerceIn(-limitX, limitX)
                    translationY = (parallax.pitch * maxOffsetPx).coerceIn(-limitY, limitY)
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shader != null) {
                            renderEffect = hazeAndBlurEffect(shader, size.width, size.height, time.floatValue, hazePx, blurPx)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                        }
                    },
            ) {
                if (backdropUrl != null && !inspection) {
                    val context = LocalContext.current
                    val request = remember(backdropUrl) {
                        ImageRequest.Builder(context).data(backdropUrl).crossfade(true).build()
                    }
                    AsyncImage(
                        model = request,
                        imageLoader = context.imageLoader, // singleton Coil de l'application
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        onSuccess = { loaded.value = true },
                        // Lu en phase de dessin uniquement : pas de recomposition pendant le fondu
                        modifier = Modifier.fillMaxSize().graphicsLayer { alpha = fade.value },
                    )
                }
            }
        }
        // Avant Android 12 : pas de flou matériel → on assombrit pour garder la profondeur et la lisibilité.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
        }
    }
}

/** Haze (ondulation) puis flou : `createChainEffect(outer, inner)` applique `inner` en premier. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun hazeAndBlurEffect(
    shader: RuntimeShader,
    width: Float,
    height: Float,
    time: Float,
    amplitudePx: Float,
    blurPx: Float,
): androidx.compose.ui.graphics.RenderEffect {
    shader.setFloatUniform("resolution", width, height)
    shader.setFloatUniform("time", time)
    shader.setFloatUniform("amplitude", amplitudePx)
    val haze = RenderEffect.createRuntimeShaderEffect(shader, "content")
    val blur = RenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
    return RenderEffect.createChainEffect(blur, haze).asComposeRenderEffect()
}

/** Vignette, halo diffus sous la carte et lente dérive lumineuse (trouble cinématique). Tout est dessiné en Draw Phase. */
@Composable
private fun CinematicOverlay(tint: Color) {
    val transition = rememberInfiniteTransition(label = "cinematic")
    val pulse: State<Float> = transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse),
        label = "haloPulse",
    )
    val drift: State<Float> = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "lightDrift",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val radius = max(size.width, size.height) * 0.75f
                val center = Offset(size.width / 2f, size.height / 2f)
                val halo = Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.45f), tint.copy(alpha = 0.12f), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.85f,
                )
                val vignette = Brush.radialGradient(
                    0.35f to Color.Transparent,
                    0.7f to Color.Black.copy(alpha = 0.45f),
                    1f to Color.Black.copy(alpha = 0.9f),
                    center = center,
                    radius = radius,
                )
                val driftRadius = max(size.width, size.height) * 0.6f
                onDrawBehind {
                    // Dérive lumineuse : large tache chaude qui glisse lentement (légère variation de luminosité).
                    val t = drift.value
                    val lightCenter = Offset(size.width * (0.2f + 0.6f * t), size.height * (0.8f - 0.6f * t))
                    drawRect(
                        brush = Brush.radialGradient(
                            listOf(tint.copy(alpha = 0.10f), Color.Transparent),
                            center = lightCenter,
                            radius = driftRadius,
                        ),
                    )
                    drawRect(brush = halo, alpha = pulse.value)
                    drawRect(brush = vignette)
                }
            },
    )
}

// region Preview

@Preview(name = "Légendaire – fond sombre", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ParallaxLegendaryScreenPreview() {
    Box(modifier = Modifier.fillMaxSize().background(PackBackground), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(width = 220.dp, height = 330.dp)
                .background(Color(0xFF1B1405), RoundedCornerShape(16.dp))
                .border(3.dp, Gold, RoundedCornerShape(16.dp)),
        )
    }
}

// endregion
