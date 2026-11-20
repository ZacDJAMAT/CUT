package com.saturne.cut.ui.screens.packopening.components.animations

/**
 * Chronologie de la révélation d'une carte ÉPIQUE, calquée sur la séquence de Pokémon TCG Pocket :
 * 1. Lueurs violettes diffuses qui émanent de la carte (bloom, onde de choc, traînée anamorphique),
 *    sur un fond sombre vignetté avec bokeh. La carte grossit légèrement.
 * 2. Les lueurs se dissipent, laissant des étoiles scintillantes.
 * 3. La carte fait un tour complet sur elle-même (on aperçoit son dos).
 * 4. Un reflet blanc balaie la carte, puis un halo éclate autour avec traînées et lens flare.
 * 5. Tout se dissipe progressivement.
 *
 * Toute la chronologie est pilotée par un unique `progress` linéaire de 0 à 1.
 */
const val EPIC_REVEAL_DURATION_MS = 2400

/** Début de l'éclatement final (traînées lumineuses). */
internal const val BURST_START = 0.6f

/** Tour complet de la carte sur l'axe Y (en degrés). */
fun epicRevealRotationY(progress: Float): Float {
    val t = ((progress - 0.25f) / 0.21f).coerceIn(0f, 1f)
    return 360f * easeInOutCubic(t)
}

/** Léger zoom pendant l'explosion de rayons, résorbé pendant la rotation. */
fun epicRevealScale(progress: Float): Float =
    1f + 0.05f * smoothstep(0.04f, 0.2f, progress) * (1f - smoothstep(0.3f, 0.46f, progress))

/** Vrai lorsque la rotation présente le dos de la carte au spectateur. */
fun epicRevealShowsBack(progress: Float): Boolean {
    val angle = epicRevealRotationY(progress) % 360f
    return angle > 90f && angle < 270f
}

/** Intensité du halo qui éclate autour de la carte après la rotation. */
internal fun haloIntensity(progress: Float): Float =
    smoothstep(0.58f, 0.63f, progress) * (1f - smoothstep(0.7f, 0.92f, progress))
