package com.saturne.cut.ui.screens.packopening.components.animations

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import kotlin.random.Random

/** Marge autour de la carte (conservée pour ne pas changer la zone de dessin). */
private val GLOW_SPILL = 170.dp

/** Plaque de chrome sombre unie, utilisée sous Android 12 ou tant que le dessin n'est pas chargé. */
private val FallbackChrome = listOf(Color(0xFF8B8E96), Color(0xFF2A2C32), Color(0xFF6E717A))

/**
 * Face chromée qui masque une carte mythique ou légendaire. [alpha] est lu au dessin (aucune recomposition) :
 * 1 = carte totalement masquée, 0 = carte dévoilée.
 */
@Composable
fun HiddenRarityGlow(
    alpha: () -> Float,
    modifier: Modifier = Modifier,
    /** Rotation du paquet, de -1 à 1 : biseau, bandes de reflets et teintes glissent avec elle. */
    tilt: () -> Float = { 0f },
    /** Légère atténuation pour les cartes de la pile. */
    spillScale: Float = 1f,
    /** Change à chaque carte : détermine le cadrage et les couleurs (aléatoire, tiré une fois par carte affichée). */
    seedKey: Any? = null,
) {
    val seed = remember(seedKey) { Random.nextFloat() * 1000f }
    val shader = rememberHiddenRarityShader()
    val brush = remember(shader) {
        if (Build.VERSION.SDK_INT >= 33 && shader != null) shaderBrush(shader) else null
    }
    val seconds by rememberElapsedSeconds()

    Box(
        modifier = modifier
            .requiredSize(CardDimensions.Width + GLOW_SPILL * 2, CardDimensions.Height + GLOW_SPILL * 2)
            .drawBehind {
                val a = alpha().coerceIn(0f, 1f)
                if (a <= 0f) return@drawBehind
                if (shader != null && brush != null && Build.VERSION.SDK_INT >= 33) {
                    drawChrome(shader, brush, ChromeUniforms(seconds, a, tilt().coerceIn(-1f, 1f), spillScale, seed))
                } else {
                    drawChromeFallback(a)
                }
            }
    )
}

/** Shader du chrome, prêt dès que le dessin du booster est décodé (null avant, ou sous Android 12). */
@Composable
private fun rememberHiddenRarityShader(): RuntimeShader? {
    val context = LocalContext.current
    val art by produceState(initialValue = BoosterArt.cached()) {
        if (value == null) value = BoosterArt.load(context)
    }
    return remember(art) {
        val bitmap = art
        if (Build.VERSION.SDK_INT >= 33 && bitmap != null) createHiddenRarityShader(bitmap) else null
    }
}

/** Secondes écoulées depuis l'entrée dans la composition, mises à jour à chaque image. */
@Composable
private fun rememberElapsedSeconds(): State<Float> {
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1_000_000_000f }
    }
    return seconds
}

private class ChromeUniforms(
    val seconds: Float,
    val alpha: Float,
    val tilt: Float,
    val spillScale: Float,
    val seed: Float,
)

@RequiresApi(33)
private fun DrawScope.drawChrome(shader: RuntimeShader, brush: ShaderBrush, uniforms: ChromeUniforms) {
    shader.setFloatUniform("size", size.width, size.height)
    shader.setFloatUniform("cardSize", CardDimensions.Width.toPx(), CardDimensions.Height.toPx())
    shader.setFloatUniform("corner", CardDimensions.Corner.toPx())
    shader.setFloatUniform("seconds", uniforms.seconds)
    shader.setFloatUniform("alpha", uniforms.alpha)
    shader.setFloatUniform("tilt", uniforms.tilt)
    shader.setFloatUniform("spillScale", uniforms.spillScale)
    shader.setFloatUniform("seed", uniforms.seed)
    drawRect(brush)
}

private fun DrawScope.drawChromeFallback(alpha: Float) {
    val cardW = CardDimensions.Width.toPx()
    val cardH = CardDimensions.Height.toPx()
    drawRoundRect(
        Brush.verticalGradient(
            FallbackChrome,
            startY = (size.height - cardH) / 2f,
            endY = (size.height + cardH) / 2f,
        ),
        topLeft = Offset((size.width - cardW) / 2f, (size.height - cardH) / 2f),
        size = Size(cardW, cardH),
        cornerRadius = CornerRadius(CardDimensions.Corner.toPx()),
        alpha = alpha,
    )
}
