package com.saturne.cut.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.util.Locale

private const val SECOND_MS = 1_000L
private const val SECONDS_PER_MINUTE = 60L

/**
 * Temps restant en « minutes:secondes » (« 13:54 », « 50:00 », « 0:01 »). Les secondes sont arrondies au-dessus : tant
 * qu'il reste du temps, on n'affiche jamais « 0:00 ». Un délai écoulé (ou négatif) donne « 0:00 ».
 */
fun formatCountdown(remainingMs: Long): String {
    val totalSeconds = (remainingMs.coerceAtLeast(0L) + SECOND_MS - 1) / SECOND_MS
    return String.format(Locale.ROOT, "%d:%02d", totalSeconds / SECONDS_PER_MINUTE, totalSeconds % SECONDS_PER_MINUTE)
}

/**
 * Millisecondes restantes avant [targetMs], recalculées localement à chaque changement de seconde affichée : la
 * ViewModel n'émet rien chaque seconde. Null sans cible ; jamais négatif.
 *
 * @param clock heure murale : le compte suit l'heure réelle, même après une mise en veille.
 */
@Composable
fun rememberRemainingMs(targetMs: Long?, clock: () -> Long = System::currentTimeMillis): Long? {
    val remaining by produceState(targetMs?.let { (it - clock()).coerceAtLeast(0L) }, targetMs) {
        if (targetMs == null) {
            value = null
            return@produceState
        }
        while (true) {
            val remainingMs = (targetMs - clock()).coerceAtLeast(0L)
            value = remainingMs
            if (remainingMs == 0L) break
            // Jusqu'au prochain changement de seconde affichée (secondes arrondies au-dessus)
            delay((remainingMs - 1) % SECOND_MS + 1)
        }
    }
    return remaining
}
