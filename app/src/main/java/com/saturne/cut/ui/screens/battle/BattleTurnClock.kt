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

/** Temps laissé au moins pour rejouer un tour dont le coup n'est pas parti (Clap! adverse pas encore vu). */
internal const val TURN_REPLAY_MIN_MILLIS = 15_000L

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

    /** Remonte le temps restant à [millis] au moins. */
    fun atLeast(millis: Long) {
        remaining.longValue = maxOf(remaining.longValue, millis)
    }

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
 * repart à plein quand [key] change (nouveau tour ou nouvelle partie), et appelle [onExpire] à zéro. [refill] : le
 * chrono garde au moins [TURN_REPLAY_MIN_MILLIS] (et repart s'il était à zéro).
 */
@Composable
internal fun rememberTurnClock(key: Any, running: Boolean, onExpire: () -> Unit, refill: Boolean = false): TurnClock {
    val clock = remember(key) { TurnClock(mutableLongStateOf(TURN_LIMIT_MILLIS)) }
    val latestOnExpire = rememberUpdatedState(onExpire)
    LaunchedEffect(clock, running, refill) {
        if (refill) clock.atLeast(TURN_REPLAY_MIN_MILLIS)
        if (running) clock.tick { latestOnExpire.value() }
    }
    return clock
}
