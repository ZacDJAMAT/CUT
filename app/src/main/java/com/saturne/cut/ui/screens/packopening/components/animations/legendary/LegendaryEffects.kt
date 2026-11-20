package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.LegendaryRevealState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

val LegendaryGold = Color(0xFFFFC94D)
private val GoldPale = Color(0xFFFFF1B8)

private class GoldParticle(val x: Float, val phase: Float, val speed: Float, val size: Float, val sway: Float)

private fun generateParticles(count: Int, seed: Int): List<GoldParticle> {
    val r = Random(seed)
    return List(count) {
        GoldParticle(
            x = r.nextFloat(),
            phase = r.nextFloat(),
            speed = 0.5f + r.nextFloat() * 1.2f,
            size = 0.6f + r.nextFloat() * 1.8f,
            sway = r.nextFloat() * 2f * PI.toFloat(),
        )
    }
}

/** Boucle 0..1 en continu, base de toutes les animations de ce fichier. */
@Composable
private fun rememberLoop(durationMs: Int): Float {
    val transition = rememberInfiniteTransition(label = "legendaryLoop")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = LinearEasing), RepeatMode.Restart),
        label = "legendaryLoopValue",
    )
    return t
}

private const val FILM_SCROLL_MS = 1100
private const val STEPS_PER_FRAME = 16

/**
 * Phase (0..1) de défilement d'un cran de perforation des bords de la bobine ; 0 quand [active] est faux.
 * Synchronisée avec le défilement des séparateurs d'images de [LegendaryFilmStripOverlay].
 */
@Composable
fun rememberFilmReelScroll(active: Boolean, stepsPerLoop: Int = STEPS_PER_FRAME): Float {
    val loop = rememberLoop(durationMs = FILM_SCROLL_MS)
    return if (active) (loop * stepsPerLoop) % 1f else 0f
}

/**
 * Séparateurs d'images qui descendent en continu dans la zone d'affiche (au même rythme que les perforations
 * des bords de la bobine), scintillement de projecteur, faisceau doré et poussière d'or qui monte.
 */
@Composable
fun LegendaryFilmStripOverlay(modifier: Modifier = Modifier, showFrameBars: Boolean = true) {
    val scroll = rememberLoop(durationMs = FILM_SCROLL_MS)
    val beam = rememberLoop(durationMs = 2600)
    val flicker = rememberLoop(durationMs = 380)
    val dust = rememberLoop(durationMs = 5000)
    val particles = remember { generateParticles(22, seed = 7) }

    Canvas(modifier = modifier) {
        val step = 12.dp.toPx() // même pas que les perforations de la bobine
        val framePeriod = step * STEPS_PER_FRAME // multiple exact du pas : la boucle est sans raccord
        val scrollY = scroll * framePeriod

        // Séparateurs d'images : bandes sombres qui descendent
        var y = scrollY - framePeriod
        while (showFrameBars && y < size.height) {
            drawRect(Color.Black.copy(alpha = 0.8f), Offset(0f, y), Size(size.width, 12.dp.toPx()))
            drawRect(LegendaryGold.copy(alpha = 0.35f), Offset(0f, y + 12.dp.toPx()), Size(size.width, 1.dp.toPx()))
            y += framePeriod
        }

        // Faisceau doré en diagonale qui balaie l'image
        val beamX = -size.width * 0.6f + beam * size.width * 2.2f
        rotate(degrees = 18f, pivot = center) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, LegendaryGold.copy(alpha = 0.32f), Color.Transparent),
                    startX = beamX,
                    endX = beamX + size.width * 0.5f,
                ),
                topLeft = Offset(beamX, -size.height),
                size = Size(size.width * 0.5f, size.height * 3f),
            )
        }

        drawGoldDust(particles, dust)

        // Scintillement du projecteur
        val flick = 0.06f + 0.07f * max(0f, sin(flicker * 2f * PI.toFloat() * 3f))
        drawRect(Color.Black.copy(alpha = flick))
    }
}

private fun DrawScope.drawGoldDust(particles: List<GoldParticle>, loop: Float) {
    particles.forEach { p ->
        val progress = (loop * p.speed + p.phase) % 1f
        val x = (p.x + sin(progress * 6f + p.sway) * 0.04f) * size.width
        val y = size.height * (1.1f - progress * 1.2f)
        val twinkle = 0.5f + 0.5f * sin((loop * 14f + p.phase * 9f))
        val alpha = sin(progress * PI.toFloat()).coerceAtLeast(0f) * twinkle
        val r = p.size * 1.6.dp.toPx()
        drawCircle(
            brush = Brush.radialGradient(
                listOf(GoldPale.copy(alpha = alpha), LegendaryGold.copy(alpha = alpha * 0.4f), Color.Transparent),
                center = Offset(x, y),
                radius = r * 3f,
            ),
            radius = r * 3f,
            center = Offset(x, y),
        )
    }
}

/**
 * Décor doré plein écran derrière la carte : halo qui monte en intensité à chaque info révélée,
 * rayons qui tournent, poussière d'or, puis explosion lumineuse à la révélation finale.
 */
@Composable
fun LegendaryGoldBackdrop(
    state: LegendaryRevealState,
    modifier: Modifier = Modifier,
) {
    val rays = rememberLoop(durationMs = 14000)
    val pulse = rememberLoop(durationMs = 1800)
    val dust = rememberLoop(durationMs = 6500)
    val particles = remember { generateParticles(40, seed = 21) }

    val targetIntensity = if (state.finished) 1f else 0.35f + 0.17f * state.revealedItems.size
    val intensity by animateFloatAsState(targetIntensity, tween(700), label = "legendaryIntensity")

    val burst = remember { Animatable(0f) }
    LaunchedEffect(state.finished) {
        if (state.finished) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(1100))
        }
    }

    Canvas(modifier = modifier) {
        val reach = size.maxDimension * 1.6f
        val breathe = 0.85f + 0.15f * sin(pulse * 2f * PI.toFloat())
        drawGoldHalo(reach, intensity, breathe)
        drawRotatingRays(reach, intensity, rotation = rays * 360f)
        drawGoldDust(particles, dust)
        drawFinalBurst(reach, burst.value)
    }
}

private fun DrawScope.drawGoldHalo(reach: Float, intensity: Float, breathe: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                LegendaryGold.copy(alpha = 0.55f * intensity * breathe),
                Color(0xFFB8860B).copy(alpha = 0.22f * intensity),
                Color.Transparent,
            ),
            center = center,
            radius = reach * 0.5f,
        ),
        radius = reach * 0.5f,
        center = center,
    )
}

/** Rayons qui tournent lentement autour de la carte. */
private fun DrawScope.drawRotatingRays(reach: Float, intensity: Float, rotation: Float) {
    val rayCount = 14
    val spread = 0.07f
    rotate(degrees = rotation, pivot = center) {
        for (i in 0 until rayCount) {
            val angle = i * 2f * PI.toFloat() / rayCount
            val path = Path().apply {
                moveTo(center.x, center.y)
                lineTo(center.x + cos(angle - spread) * reach, center.y + sin(angle - spread) * reach)
                lineTo(center.x + cos(angle + spread) * reach, center.y + sin(angle + spread) * reach)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.radialGradient(
                    listOf(GoldPale.copy(alpha = 0.2f * intensity), Color.Transparent),
                    center = center,
                    radius = reach * 0.7f,
                ),
            )
        }
    }
}

/** Explosion finale : onde dorée qui s'élargit et s'éteint. */
private fun DrawScope.drawFinalBurst(reach: Float, burst: Float) {
    if (burst !in 0.001f..0.999f) return
    val fade = 1f - burst
    val radius = reach * 0.15f + reach * 0.6f * burst
    drawCircle(
        brush = Brush.radialGradient(
            listOf(GoldPale.copy(alpha = 0.85f * fade), LegendaryGold.copy(alpha = 0.4f * fade), Color.Transparent),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}
