package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Palette d'une révélation : violette pour l'épique, dorée pour la légendaire. */
class RevealTint(
    hazeInner: Color,
    hazeOuter: Color,
    val bloomCore: Color,
    val bloomOuter: Color,
    val ring: Color,
    val streak: Color,
    val halo: Color,
    val flash: Color,
    val iridescent: List<Color>,
    val sparkles: List<Color>,
) {
    internal val hazeStops = smoothStops(0f, 1f, hazeInner, hazeOuter)
}

val EpicTint = RevealTint(
    hazeInner = Color(0xFF3A1D68),
    hazeOuter = Color(0xFF070312),
    bloomCore = Color(0xFF8C5CD6),
    bloomOuter = Color(0xFF5E32A8),
    ring = Color(0xFFB88CFF),
    streak = Color(0xFFD2B4FF),
    halo = Color(0xFFE8D8FF),
    flash = Color.White,
    iridescent = listOf(
        Color(0xFFD27CFF), Color(0xFFFF8FD8), Color(0xFF8C9CFF),
        Color(0xFFB08CFF), Color(0xFF7FD0FF), Color(0xFFE2C8FF),
    ),
    sparkles = listOf(Color.White, Color(0xFFFFC4F0), Color(0xFFC4F0FF), Color(0xFFFFF1B8)),
)

val LegendaryTint = RevealTint(
    hazeInner = Color(0xFF5C3B07),
    hazeOuter = Color(0xFF0E0802),
    bloomCore = Color(0xFFFFC94D),
    bloomOuter = Color(0xFFB8860B),
    ring = Color(0xFFFFD97A),
    streak = Color(0xFFFFE9A8),
    halo = Color(0xFFFFE08A),
    flash = Color(0xFFFFF6D6),
    iridescent = listOf(
        Color(0xFFFFC94D), Color(0xFFFFA726), Color(0xFFFFE082),
        Color(0xFFE6A800), Color(0xFFFFD54F), Color(0xFFFFF1B8),
    ),
    sparkles = listOf(Color.White, Color(0xFFFFE08A), Color(0xFFFFF1B8), Color(0xFFFFC94D)),
)

/** Dégradés échantillonnés finement avec une courbe douce, pour éviter les bandes visibles. */
internal fun smoothStops(
    from: Float,
    to: Float,
    startColor: Color,
    endColor: Color,
    steps: Int = 24,
): Array<Pair<Float, Color>> = Array(steps + 1) { i ->
    val t = i / steps.toFloat()
    (from + (to - from) * t) to lerp(startColor, endColor, smoothstep(0f, 1f, t))
}
