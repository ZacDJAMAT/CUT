package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Lévitation lente et discrète : le sachet flotte sans attirer l'œil plus que la consigne. */
private const val LEVITATION_PERIOD_MS = 4000
private val LevitationAmplitude = 3.dp
private const val SWAY_DEGREES = 0.35f

/** Les pointillés de la ligne avancent d'un motif par tour : lentement, pour guider sans agiter. */
private const val MARCH_PERIOD_MS = 2400

private const val TWO_PI = (2 * PI).toFloat()
private const val HALF_PI = (PI / 2).toFloat()

/** Horloges en boucle (0..1) de la lévitation et des pointillés de la ligne, lues au dessin. */
@Stable
internal class PackMotion(
    private val levitation: State<Float>,
    private val march: State<Float>,
) {
    fun bobPx(density: Density): Float = sin(levitation.value * TWO_PI) * with(density) { LevitationAmplitude.toPx() }

    /** Décalé d'un quart de tour sur la lévitation : le sachet penche en changeant de sens. */
    fun swayDegrees(): Float = sin(levitation.value * TWO_PI + HALF_PI) * SWAY_DEGREES

    val marchPhase: Float get() = march.value
}

@Composable
internal fun rememberPackMotion(): PackMotion {
    val transition = rememberInfiniteTransition(label = "sealedPack")
    val levitation = transition.loop(LEVITATION_PERIOD_MS, "levitation")
    val march = transition.loop(MARCH_PERIOD_MS, "march")
    return remember(levitation, march) { PackMotion(levitation, march) }
}

/** Horloge linéaire 0..1 qui recommence toutes les [periodMs]. */
@Composable
private fun InfiniteTransition.loop(periodMs: Int, label: String): State<Float> =
    animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMs, easing = LinearEasing), RepeatMode.Restart),
        label = label,
    )
