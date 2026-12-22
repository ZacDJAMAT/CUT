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

    /**
     * Décompte image par image jusqu'à zéro, puis [onExpire]. Annulé en pause : le temps restant est gardé. Compté à l'horloge
     * murale : l'app en arrière-plan ou l'écran éteint n'envoie plus d'images, mais le temps passé compte au retour (le
     * temps des images, lui, s'arrête avec l'appareil : quitter et revenir redonnerait du temps).
     */
    suspend fun tick(onExpire: () -> Unit) {
        var last = System.currentTimeMillis()
        while (remaining.longValue > 0L) {
            withFrameMillis { }
            val now = System.currentTimeMillis()
            remaining.longValue = (remaining.longValue - (now - last).coerceAtLeast(0L)).coerceAtLeast(0L)
            last = now
        }
        onExpire()
    }
}

/**
 * Temps restant d'un tour démarré à [startedAtMillis] (horloge de l'appareil), à l'heure [nowMillis] : de 0 à
 * [TURN_LIMIT_MILLIS], donc jamais plus qu'un tour plein, quel que soit l'écart d'horloge. Sans début connu : un tour plein.
 */
internal fun remainingTurnMillis(startedAtMillis: Long?, nowMillis: Long): Long =
    if (startedAtMillis == null) TURN_LIMIT_MILLIS else (TURN_LIMIT_MILLIS - (nowMillis - startedAtMillis)).coerceIn(0L, TURN_LIMIT_MILLIS)

/**
 * Chrono du tour : tourne tant que [running] est vrai (pas pendant une annonce, un déroulé ou une fenêtre ouverte),
 * repart à plein quand [key] change (nouveau tour ou nouvelle partie), et appelle [onExpire] à zéro. Créé en cours de tour
 * (reprise, écran recréé), il se cale sur [startedAtMillis], le démarrage réel du tour. [onStarted] : appelé quand il
 * tourne, pour que le démarrage soit retenu hors de l'écran.
 */
@Composable
internal fun rememberTurnClock(key: Any, startedAtMillis: Long?, running: Boolean, onStarted: () -> Unit, onExpire: () -> Unit): TurnClock {
    val clock = remember(key) { TurnClock(mutableLongStateOf(remainingTurnMillis(startedAtMillis, System.currentTimeMillis()))) }
    val latestOnExpire = rememberUpdatedState(onExpire)
    val latestOnStarted = rememberUpdatedState(onStarted)
    LaunchedEffect(clock, running) {
        if (!running) return@LaunchedEffect
        latestOnStarted.value()
        clock.tick { latestOnExpire.value() }
    }
    return clock
}
