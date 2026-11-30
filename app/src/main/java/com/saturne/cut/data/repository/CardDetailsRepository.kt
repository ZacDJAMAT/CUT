package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardDetails
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CutCardModel
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Fiche d'une carte pour son aperçu : demandée à TMDB (la base locale n'a ni synopsis, ni biographie, ni image horizontale),
 * gardée en mémoire. Hors ligne, l'aperçu se contente de [localCardDetails].
 */
object CardDetailsRepository {

    private const val NETWORK_TIMEOUT_MS = 6_000L

    private val cache = ConcurrentHashMap<String, CardDetails>()

    /** Null si TMDB n'a pas pu répondre ; un nouvel essai aura lieu à la prochaine ouverture. */
    suspend fun load(card: CutCardModel): CardDetails? {
        cache[card.id]?.let { return it }
        val tmdbId = card.tmdbId ?: return null
        val details = withContext(Dispatchers.IO) {
            withTimeoutOrNull(NETWORK_TIMEOUT_MS) {
                try {
                    fetch(card.kind, tmdbId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }
        return details?.also { cache[card.id] = it }
    }

    private suspend fun fetch(kind: CardKind, tmdbId: Int): CardDetails {
        val api = TmdbNetworkClient.api
        return when (kind) {
            CardKind.MOVIE -> api.getMovieSheet(tmdbId).toCardDetails()
            CardKind.SERIES -> api.getTvSheet(tmdbId).toCardDetails()
            CardKind.ACTOR, CardKind.DIRECTOR -> api.getPersonSheet(tmdbId).toCardDetails(director = kind == CardKind.DIRECTOR)
        }
    }
}
