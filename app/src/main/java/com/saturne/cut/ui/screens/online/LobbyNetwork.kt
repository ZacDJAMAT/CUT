package com.saturne.cut.ui.screens.online

import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchException
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/* Outils réseau du salon en ligne : écoute bornée du match, lecture ponctuelle, appels bornés. */

/** Borne d'un appel réseau du salon, en millisecondes. */
internal val NETWORK_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(OnlineProtocol.NETWORK_TIMEOUT_S.toLong())

/** Ce que l'écoute du match a vu : le match quand [until] est vrai, ou rien avant le délai. */
internal sealed interface Seen {
    data class Match(val info: MatchInfo?) : Seen
    data object Late : Seen
}

/** Écoute le match jusqu'à ce que [until] soit vrai, au plus [timeoutMs] ; null si l'écoute a échoué. */
internal suspend fun watchUntil(store: OnlineMatchStore, code: String, timeoutMs: Long, until: (MatchInfo?) -> Boolean): Seen? =
    try {
        withTimeoutOrNull(timeoutMs.coerceAtLeast(0L)) { Seen.Match(store.observe(code).first(until)) } ?: Seen.Late
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

/** Le match tel qu'il est maintenant (première valeur de l'écoute). */
internal suspend fun readOnce(store: OnlineMatchStore, code: String): Result<MatchInfo?> = try {
    Result.success(store.observe(code).first())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}

/** Un appel ponctuel borné à [OnlineProtocol.NETWORK_TIMEOUT_S] : au-delà, [OnlineError.NETWORK]. */
internal suspend fun <T> bounded(block: suspend () -> Result<T>): Result<T> =
    withTimeoutOrNull(NETWORK_TIMEOUT_MS) { block() } ?: Result.failure(OnlineMatchException(OnlineError.NETWORK))

internal fun errorOf(error: Throwable): OnlineError = (error as? OnlineMatchException)?.error ?: OnlineError.NETWORK
