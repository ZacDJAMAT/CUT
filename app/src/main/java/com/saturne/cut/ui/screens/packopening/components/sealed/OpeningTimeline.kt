package com.saturne.cut.ui.screens.packopening.components.sealed

import com.saturne.cut.ui.screens.packopening.components.animations.bump
import com.saturne.cut.ui.screens.packopening.components.animations.smoothstep

/**
 * Chronologie de l'ouverture du sachet, une fois la ligne coupée, calquée sur Pokémon TCG Pocket :
 * 1. Un éclair blanc s'étire sur la ligne puis s'affine en trait ; le voile sombre de la découpe retombe.
 * 2. Le rabat s'envole en ruban vers la droite ; le bord ouvert brille et le corps ondule.
 * 3. Le projecteur descend d'en haut sur l'ouverture, aux couleurs de la meilleure carte (chrome si elle est cachée).
 * 4. Le corps descend hors de l'écran pendant que la première carte monte ; la lumière s'éteint avec lui.
 *
 * La même pour toutes les raretés : seule la couleur de la lumière change, jamais un temps (les raretés cachées
 * restent indiscernables). Chaque fenêtre reçoit le temps écoulé depuis la découpe, en ms, et rend 0..1 ; les courbes
 * d'accélération s'appliquent au dessin.
 */
internal object OpeningTimeline {
    const val OPENING_MS = 1800

    const val FLASH_GROW_MS = 70
    const val FLASH_THIN_END_MS = 190

    /** Le voile retombe dès que l'éclair a atteint sa pleine largeur. */
    const val DIM_RELEASE_START_MS = FLASH_GROW_MS
    const val DIM_RELEASE_MS = 40

    const val FLAP_START_MS = 30
    const val FLAP_FLIGHT_MS = 600

    const val RIM_GLOW_START_MS = 80
    const val RIM_GLOW_PEAK_MS = 250
    const val RIM_GLOW_END_MS = 900

    const val BODY_WOBBLE_START_MS = 80
    const val BODY_WOBBLE_END_MS = 700

    /** Les cartes prennent la main ici (`onOpened`) : la pile monte pendant que le corps descend. */
    const val BODY_DROP_START_MS = 1000
    const val BODY_DROP_MS = 300

    const val SPOT_RISE_START_MS = 150
    const val SPOT_RISE_END_MS = 550

    /**
     * Le projecteur s'éteint pendant la chute du corps, et au plus tard à sa fin, quand la pile est en place : la
     * première carte (souvent la moins rare) ne doit pas rester baignée de la couleur de la meilleure.
     */
    const val SPOT_FADE_START_MS = BODY_DROP_START_MS
    const val SPOT_FADE_END_MS = BODY_DROP_START_MS + BODY_DROP_MS

    /** Éclair qui s'étire sur la ligne. */
    fun flashGrow(ms: Float): Float = window(0, FLASH_GROW_MS, ms)

    /** Éclair qui s'affine en trait plein écran puis disparaît. */
    fun flashThin(ms: Float): Float = window(FLASH_GROW_MS, FLASH_THIN_END_MS, ms)

    /** Part du voile sombre déjà retombée : multiplier l'assombrissement par `1 - dimRelease`. */
    fun dimRelease(ms: Float): Float = window(DIM_RELEASE_START_MS, DIM_RELEASE_START_MS + DIM_RELEASE_MS, ms)

    /** Envol du rabat, de la ligne jusqu'à sa sortie à droite de l'écran. */
    fun flapFlight(ms: Float): Float = window(FLAP_START_MS, FLAP_START_MS + FLAP_FLIGHT_MS, ms)

    /** Éclat du bord ouvert : monte jusqu'au pic puis s'éteint. */
    fun rimGlow(ms: Float): Float = bump(RIM_GLOW_START_MS.toFloat(), RIM_GLOW_PEAK_MS.toFloat(), RIM_GLOW_END_MS.toFloat(), ms)

    /** Ondulation du corps après l'arrachement du rabat. */
    fun bodyWobble(ms: Float): Float = window(BODY_WOBBLE_START_MS, BODY_WOBBLE_END_MS, ms)

    /** Descente du faisceau depuis la lampe jusqu'à l'ouverture. */
    fun spotRise(ms: Float): Float = window(SPOT_RISE_START_MS, SPOT_RISE_END_MS, ms)

    /** Intensité du projecteur : s'allume, tient, puis s'éteint pendant la chute du corps. */
    fun spotStrength(ms: Float): Float =
        smoothstep(SPOT_RISE_START_MS.toFloat(), SPOT_RISE_END_MS.toFloat(), ms) *
            (1f - smoothstep(SPOT_FADE_START_MS.toFloat(), SPOT_FADE_END_MS.toFloat(), ms))

    /** Chute du corps hors de l'écran. */
    fun bodyDrop(ms: Float): Float = window(BODY_DROP_START_MS, BODY_DROP_START_MS + BODY_DROP_MS, ms)

    /** Progression linéaire de [startMs] à [endMs], bornée à 0..1. */
    private fun window(startMs: Int, endMs: Int, ms: Float): Float = ((ms - startMs) / (endMs - startMs)).coerceIn(0f, 1f)
}
