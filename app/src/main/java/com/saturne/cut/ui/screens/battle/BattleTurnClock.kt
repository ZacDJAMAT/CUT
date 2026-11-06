package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameMillis

/** Temps imparti pour jouer un tour. */
internal const val TURN_LIMIT_MILLIS = 60_000L

/** En dessous de ce temps restant, le bouton « ACTION ! » clignote en rouge. */
internal const val TURN_URGENT_MILLIS = 10_000L

/** En dessous de ce temps restant, le bouton « ACTION ! » pulse en taille. */
internal const val TURN_PULSE_MILLIS = 5_000L

/**
 * Chrono d'un tour. [fraction] (de 1 à 0) n'est lu qu'à la phase de dessin, donc le décompte ne recompose rien ;
 * [urgent] ne change qu'une fois, à 10 s de la fin, [pulsing] à 5 s. Les deux s'éteignent à zéro : le bouton revient à sa couleur d'origine.
 */
internal class TurnClock(private val remaining: MutableLongState) {
    val fraction: () -> Float = { remaining.longValue / TURN_LIMIT_MILLIS.toFloat() }
    val urgent: State<Boolean> = derivedStateOf { remaining.longValue in 1L..TURN_URGENT_MILLIS }
    val pulsing: State<Boolean> = derivedStateOf { remaining.longValue in 1L..TURN_PULSE_MILLIS }

    /** Décompte image par image jusqu'à zéro, puis [onExpire]. Annulé en pause : le temps restant est gardé. */
    suspend fun tick(onExpire: () -> Unit) {
        var last = withFrameMillis { it }
        while (remaining.longValue > 0L) {
            val now = withFrameMillis { it }
            remaining.longValue = (remaining.longValue - (now - last)).coerceAtLeast(0L)
            last = now
        }
        onExpire()
    }
}

/**
 * Chrono du tour : tourne tant que [running] est vrai (pas pendant une annonce, un déroulé ou une fenêtre ouverte),
 * repart à plein quand [key] change (nouveau tour ou nouvelle partie), et appelle [onExpire] à zéro.
 */
@Composable
internal fun rememberTurnClock(key: Any, running: Boolean, onExpire: () -> Unit): TurnClock {
    val clock = remember(key) { TurnClock(mutableLongStateOf(TURN_LIMIT_MILLIS)) }
    val latestOnExpire = rememberUpdatedState(onExpire)
    LaunchedEffect(clock, running) {
        if (running) clock.tick { latestOnExpire.value() }
    }
    return clock
}
