package com.saturne.cut.ui.screens.packopening.components.animations

import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** Interpolation douce (Hermite) entre [edge0] et [edge1], bornée à 0..1. */
internal fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Monte de 0 à 1 entre [start] et [peak], redescend à 0 en [end]. */
internal fun bump(start: Float, peak: Float, end: Float, x: Float): Float =
    smoothstep(start, peak, x) * (1f - smoothstep(peak, end, x))

internal fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f

internal fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

/** Pseudo-hasard stable entre 0 et 1 : un même (a, b, c) donne toujours la même valeur. */
internal fun hash01(a: Int, b: Int = 0, c: Int = 0): Float {
    val v = sin(a * 12.9898 + b * 78.233 + c * 37.719) * 43758.5453
    return (v - floor(v)).toFloat()
}

/** Interpolation linéaire `start + (end - start) * fraction`. */
internal fun lerpFloat(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction
