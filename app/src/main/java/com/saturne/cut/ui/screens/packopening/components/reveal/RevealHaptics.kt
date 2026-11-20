package com.saturne.cut.ui.screens.packopening.components.reveal

import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryVibration
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MYTHIC_BURN_MS
import kotlin.random.Random

/** Pas des formes d'onde lissées : des paliers de 20 ms sont imperceptibles. */
private const val STEP_MS = 20

/**
 * Vibrations de la révélation des cartes. Chacune remplace la précédente ; repli sur le retour haptique du système
 * (pour l'impact seulement) si l'appareil n'a pas de vibreur.
 */
internal class RevealHaptics(private val vibrator: Vibrator?, private val haptic: HapticFeedback) {

    fun play(kind: LegendaryVibration) {
        if (kind == LegendaryVibration.STOP) {
            vibrator?.cancel()
            return
        }
        if (vibrator == null || !vibrator.hasVibrator()) {
            if (kind == LegendaryVibration.IMPACT) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            return
        }
        effectFor(kind)?.let(vibrator::vibrate)
    }

    fun cancel() {
        vibrator?.cancel()
    }
}

@Composable
internal fun rememberRevealHaptics(): RevealHaptics {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    return remember(context, haptic) { RevealHaptics(context.getSystemService(Vibrator::class.java), haptic) }
}

/** Forme d'onde de chaque vibration ; null pour [LegendaryVibration.STOP], qui coupe la vibration en cours. */
private fun effectFor(kind: LegendaryVibration): VibrationEffect? = when (kind) {
    // Une seule longue vibration continue qui démarre tout doucement et monte sans palier visible
    LegendaryVibration.START -> smoothRampVibration(durationMs = 3200, from = 12, to = 255)
    LegendaryVibration.IMPACT ->
        VibrationEffect.createWaveform(longArrayOf(0, 45, 35, 80), intArrayOf(0, 255, 0, 255), -1)
    // Gronde qui monte (1,25 s), coup à l'éclat, puis écho qui s'éteint : tout en paliers de 20 ms, sans à-coups
    LegendaryVibration.EPIC -> smoothEpicVibration(leadSteps = 21, riseSteps = 46)
    // Carte épique normale : seulement quatre petits tapotements légers (début de la rotation, milieu de la
    // rotation, éclat blanc, fin), calqués sur la séquence de 2,4 s
    LegendaryVibration.EPIC_CARD -> VibrationEffect.createWaveform(
        longArrayOf(450, 20, 480, 25, 375, 35, 925, 30),
        intArrayOf(0, 50, 0, 70, 0, 110, 0, 90),
        -1
    )
    LegendaryVibration.BURN -> crackleVibration(durationMs = MYTHIC_BURN_MS)
    LegendaryVibration.STOP -> null
}

/** Forme d'onde de [steps] paliers de 20 ms, d'amplitude [amplitude] (déjà bornée à 1..255). */
private inline fun steppedWaveform(steps: Int, amplitude: (index: Int) -> Int): VibrationEffect {
    val amplitudes = IntArray(steps) { amplitude(it) }
    return VibrationEffect.createWaveform(LongArray(steps) { STEP_MS.toLong() }, amplitudes, -1)
}

/**
 * Crépitement du feu : une base qui monte avec l'incendie, irrégulière, et ponctuée de petits claquements
 * plus forts. Déterministe (graine fixe), donc identique à chaque lecture.
 */
private fun crackleVibration(durationMs: Int): VibrationEffect {
    val steps = durationMs / STEP_MS
    val random = Random(5)
    return steppedWaveform(steps) { i ->
        val t = (i + 1) / steps.toFloat()
        val base = 35f + 150f * t
        val amplitude = if (random.nextFloat() < 0.1f) 120f + 135f * t else base * (0.45f + 0.75f * random.nextFloat())
        amplitude.toInt().coerceIn(1, 255)
    }
}

/**
 * Court silence, montée continue (0,9 s) jusqu'au coup de l'éclat (100 ms à fond, calqué sur le voile blanc
 * à environ 1,35 s), puis décroissance continue (0,4 s).
 */
private fun smoothEpicVibration(leadSteps: Int, riseSteps: Int): VibrationEffect {
    val peakSteps = 5
    val fallSteps = 20
    return steppedWaveform(leadSteps + riseSteps + peakSteps + fallSteps) { i ->
        if (i < leadSteps) return@steppedWaveform 0
        val j = i - leadSteps
        when {
            j < riseSteps -> {
                val t = (j + 1) / riseSteps.toFloat()
                (20 + 190 * t * t).toInt()
            }
            j < riseSteps + peakSteps -> 255
            else -> {
                val t = (j - riseSteps - peakSteps + 1) / fallSteps.toFloat()
                (200 * (1f - t) * (1f - t)).toInt()
            }
        }.coerceIn(1, 255)
    }
}

/**
 * Rampe d'amplitude lisse, sur une courbe qui reste douce au début et s'accélère vers la fin,
 * pour que la vibration « démarre doucement et va de plus en plus fort ».
 */
private fun smoothRampVibration(durationMs: Int, from: Int, to: Int): VibrationEffect {
    val steps = durationMs / STEP_MS
    return steppedWaveform(steps) { i ->
        val t = (i + 1) / steps.toFloat()
        (from + (to - from) * t * t).toInt().coerceIn(1, 255)
    }
}
