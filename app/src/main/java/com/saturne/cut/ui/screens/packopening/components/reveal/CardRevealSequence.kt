package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import com.saturne.cut.ui.screens.packopening.components.animations.EPIC_REVEAL_DURATION_MS
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryVibration
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.playLegendaryReveal

/** Durée de la brillance d'une carte rare. */
private const val RARE_SHINE_MS = 1100

/**
 * Joue la révélation de la carte (rien pour une commune). Volontairement non interruptible : le saut automatique reprend à sa fin.
 * [onImmersiveChange] est vrai pendant la pellicule légendaire, qui prend tout l'écran.
 */
internal suspend fun CardRevealController.play(
    haptics: RevealHaptics,
    onAnimationStateChange: (Boolean) -> Unit,
    onImmersiveChange: (Boolean) -> Unit,
) {
    isAnimating = isSpecial
    onAnimationStateChange(isSpecial)
    sparkleProgress.snapTo(0f)
    val film = legendary
    if (film != null) {
        playLegendary(film, haptics, onImmersiveChange)
    } else if (isSpecial) {
        playSimpleReveal(haptics)
    }
    isAnimating = false
    onAnimationStateChange(false)
}

/** Carte rare (brillance) ou épique (rotation, avec la même vibration que la séquence épique d'une légendaire). */
private suspend fun CardRevealController.playSimpleReveal(haptics: RevealHaptics) {
    try {
        if (isEpic) haptics.play(LegendaryVibration.EPIC_CARD)
        // La révélation épique gère ses propres courbes à partir d'une progression linéaire
        val spec = if (isEpic) tween<Float>(EPIC_REVEAL_DURATION_MS, easing = LinearEasing)
        else tween(RARE_SHINE_MS, easing = FastOutSlowInEasing)
        sparkleProgress.animateTo(targetValue = 1f, animationSpec = spec)
    } finally {
        if (isEpic) haptics.cancel()
    }
}

private suspend fun CardRevealController.playLegendary(
    film: LegendaryFilmAnimation,
    haptics: RevealHaptics,
    onImmersiveChange: (Boolean) -> Unit,
) {
    onImmersiveChange(true)
    try {
        val mythic = mythic
        playLegendaryReveal(
            card = film.card,
            scroller = film.scroller,
            skip = film.skip,
            filmIn = film::zoomIn,
            filmOut = { fast -> leaveFilm(film, fast) },
            burnFilm = if (mythic != null) ({ mythic.burn(film.card.mythDescription, haptics) }) else null,
            veilFilm = if (mythic != null) ({ mythic.veilSkippedFilm() }) else null,
            playEpic = { if (mythic != null) mythic.fall(haptics) else playGoldenEpic(film) },
            onVibrate = haptics::play,
            onState = { film.revealState = it },
        )
    } finally {
        haptics.cancel()
        onImmersiveChange(false)
    }
}

/** Sortie de la pellicule : la mythique disparaît sur l'écran noir, la légendaire dézoome vers la carte. */
private suspend fun CardRevealController.leaveFilm(film: LegendaryFilmAnimation, fast: Boolean) {
    val mythic = mythic
    if (mythic != null) {
        mythic.hideCard()
        film.cutToCard()
    } else {
        film.zoomOut(fast)
    }
    film.filmActive = false
}

/** Séquence épique dorée sur la carte complète. */
private suspend fun CardRevealController.playGoldenEpic(film: LegendaryFilmAnimation) {
    film.intro = true
    sparkleProgress.snapTo(0f)
    sparkleProgress.animateTo(1f, tween(EPIC_REVEAL_DURATION_MS, easing = LinearEasing))
    film.intro = false
}
