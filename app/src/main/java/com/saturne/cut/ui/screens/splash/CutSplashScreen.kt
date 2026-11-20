package com.saturne.cut.ui.screens.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import kotlin.math.hypot
import kotlin.random.Random
import kotlinx.coroutines.delay

// Déroulé : logo CUT en noir et blanc sur une vieille copie, puis iris de fin de plan
private const val LOGO_IN_MS = 600
private const val LOGO_HOLD_MS = 900L
private const val IRIS_MS = 420
private const val BLACK_HOLD_MS = 120L
private const val EXIT_MS = 260
private const val REDUCED_MOTION_HOLD_MS = 700L

/** Le grain change 24 fois par seconde, les rayures et poussières 12 fois : le rythme d'une vraie pellicule. */
private const val GRAIN_FRAME_NANOS = 41_666_667L
private const val DUST_FRAME_NANOS = 83_333_333L

/** Proportions du logo CUT (viewBox du SVG). */
private const val LOGO_ASPECT_RATIO = 1533.79f / 1812.5f

/**
 * Écran de démarrage « vieux cinéma » : logo en noir et blanc avec grain de pellicule,
 * puis iris qui se referme. Il s'affiche par-dessus l'application et appelle [onFinished] une fois fondu.
 * Sans animations système, il se limite au logo en noir et blanc, sans grain.
 */
@Composable
fun CutSplashScreen(onFinished: () -> Unit, modifier: Modifier = Modifier) {
    val motion = rememberSystemMotionEnabled()
    val currentOnFinished by rememberUpdatedState(onFinished)

    val logoIn = remember { Animatable(0f) }     // apparition du logo
    val iris = remember { Animatable(0f) }       // 0 = plein cadre, 1 = iris fermé
    val exit = remember { Animatable(0f) }       // fondu de sortie vers l'app

    // Horloge d'image : lue seulement en phase de dessin, la composition n'est jamais relancée
    var frameNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        if (!motion) {
            logoIn.snapTo(1f)
            delay(REDUCED_MOTION_HOLD_MS)
        } else {
            logoIn.animateTo(1f, tween(LOGO_IN_MS, easing = FastOutSlowInEasing))
            delay(LOGO_HOLD_MS)
            iris.animateTo(1f, tween(IRIS_MS, easing = FastOutSlowInEasing))
            delay(BLACK_HOLD_MS)
        }
        exit.animateTo(1f, tween(EXIT_MS))
        currentOnFinished()
    }

    if (motion) {
        LaunchedEffect(Unit) {
            while (true) withFrameNanos { frameNanos = it }
        }
    }

    val grayscale = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }

    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .graphicsLayer { alpha = 1f - exit.value }
            // L'écran de démarrage absorbe les touchers : l'app dessous n'est pas utilisable avant la fin
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.logo_cut),
            contentDescription = "CUT",
            contentScale = ContentScale.Fit,
            colorFilter = grayscale,
            modifier = Modifier
                .fillMaxWidth(0.62f)
                .aspectRatio(LOGO_ASPECT_RATIO)
                .graphicsLayer {
                    // Léger travelling avant pendant l'apparition
                    val scale = 1.05f - 0.05f * logoIn.value
                    scaleX = scale
                    scaleY = scale
                    alpha = logoIn.value.coerceIn(0f, 1f)
                },
        )

        // Défauts de pellicule, par-dessus tout, jusqu'à l'iris
        if (motion) {
            Canvas(Modifier.fillMaxSize()) { drawFilmDefects(frameNanos) }
        }

        // Iris : le noir se referme sur le centre du cadre
        Canvas(Modifier.fillMaxSize()) {
            val closed = iris.value
            if (closed > 0f) {
                val maxRadius = hypot(size.width, size.height) / 2f
                val hole = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(0f, 0f, size.width, size.height))
                    addOval(Rect(center, maxRadius * (1f - closed)))
                }
                drawPath(hole, Color.Black)
            }
        }
    }
}

/** Grain, poussières, rayures verticales, scintillement et vignette d'une vieille copie. */
private fun DrawScope.drawFilmDefects(frameNanos: Long) {
    val w = size.width
    val h = size.height

    // Grain : points clairs et sombres qui changent à chaque image
    val grain = Random(frameNanos / GRAIN_FRAME_NANOS)
    repeat(160) {
        val tone = if (grain.nextBoolean()) Color.White else Color.Black
        drawRect(
            color = tone.copy(alpha = 0.05f + 0.18f * grain.nextFloat()),
            topLeft = Offset(grain.nextFloat() * w, grain.nextFloat() * h),
            size = Size((1 + grain.nextInt(3)).dp.toPx(), (1 + grain.nextInt(3)).dp.toPx()),
        )
    }

    // Poussières et rayures : plus lentes que le grain, et seulement par moments
    val dust = Random(frameNanos / DUST_FRAME_NANOS)
    repeat(2) {
        if (dust.nextFloat() < 0.55f) {
            val x = dust.nextFloat() * w
            drawLine(
                Color.White.copy(alpha = 0.10f + 0.25f * dust.nextFloat()),
                Offset(x, 0f),
                Offset(x + (dust.nextFloat() - 0.5f) * 4.dp.toPx(), h),
                strokeWidth = (0.5f + dust.nextFloat()).dp.toPx(),
            )
        }
    }
    repeat(4) {
        if (dust.nextFloat() < 0.5f) {
            drawCircle(
                color = (if (dust.nextBoolean()) Color.White else Color.Black).copy(alpha = 0.45f),
                radius = (1 + 2 * dust.nextFloat()).dp.toPx(),
                center = Offset(dust.nextFloat() * w, dust.nextFloat() * h),
            )
        }
    }

    // Scintillement de la luminosité d'une image à l'autre
    drawRect(Color.Black.copy(alpha = 0.03f + 0.10f * Random(frameNanos / GRAIN_FRAME_NANOS + 7).nextFloat()))

    // Vignette : les bords du cadre sont plus sombres
    drawRect(
        Brush.radialGradient(
            0.45f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.8f),
            center = center,
            radius = hypot(w, h) / 2f,
        ),
    )
}
