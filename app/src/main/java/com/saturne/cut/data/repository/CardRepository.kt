package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.TmdbApiService
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class CardRepository(
    private val api: TmdbApiService = TmdbNetworkClient.api
) {
    suspend fun fetchSampleCards(): Result<List<CutCardModel>> = runCatching {
        coroutineScope {
            // Appels parallèles pour un chargement ultra-rapide
            val moviesDeferred = async { api.getPopularMovies() }
            val seriesDeferred = async { api.getPopularSeries() }
            val peopleDeferred = async { api.getPopularPeople() }

            val movies = moviesDeferred.await().results.take(6).map { TmdbCardMapper.fromMovie(it) }
            val series = seriesDeferred.await().results.take(4).map { TmdbCardMapper.fromSeries(it) }
            val people = peopleDeferred.await().results.take(4).map { TmdbCardMapper.fromPerson(it) }

            (movies + series + people).shuffled()
        }
    }

    suspend fun searchCards(query: String): Result<List<CutCardModel>> = runCatching {
        coroutineScope {
            val moviesDeferred = async { api.searchMovies(query) }
            val seriesDeferred = async { api.searchSeries(query) }
            val peopleDeferred = async { api.searchPeople(query) }

            val movies = moviesDeferred.await().results.take(6).map { TmdbCardMapper.fromMovie(it) }
            val series = seriesDeferred.await().results.take(4).map { TmdbCardMapper.fromSeries(it) }
            val people = peopleDeferred.await().results.take(4).map { TmdbCardMapper.fromPerson(it) }

            // On garde l'ordre de pertinence : Films, puis Séries, puis Personnalités
            movies + series + people
        }
    }
}