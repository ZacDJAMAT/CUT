package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.TmdbApiService
import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

class CardRepository(
    private val api: TmdbApiService = TmdbNetworkClient.api
) {
    // Cache mémoire pour que l'ouverture de pack soit instantanée (0ms de latence)
    private var cachedGachaPool: Map<CardRarity, List<CutCardModel>>? = null

    suspend fun fetchSampleCards(): Result<List<CutCardModel>> = runCatching {
        coroutineScope {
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

            movies + series + people
        }
    }

    /**
     * Construit et met en cache le réservoir de cartes pour le Gacha (les 5 raretés).
     */
    suspend fun getOrBuildGachaPool(): Result<Map<CardRarity, List<CutCardModel>>> = runCatching {
        cachedGachaPool?.let { return@runCatching it }

        coroutineScope {
            val popMovies1 = async { api.getPopularMovies(page = 1).results.map { TmdbCardMapper.fromMovie(it) } }
            val popMovies2 = async { api.getPopularMovies(page = 2).results.map { TmdbCardMapper.fromMovie(it) } }
            val topMovies1 = async { api.getTopRatedMovies(page = 1).results.map { TmdbCardMapper.fromMovie(it) } }
            val topMovies2 = async { api.getTopRatedMovies(page = 2).results.map { TmdbCardMapper.fromMovie(it) } }
            val popSeries = async { api.getPopularSeries(page = 1).results.map { TmdbCardMapper.fromSeries(it) } }
            val topSeries = async { api.getTopRatedSeries(page = 1).results.map { TmdbCardMapper.fromSeries(it) } }
            val people1 = async { api.getPopularPeople(page = 1).results.map { TmdbCardMapper.fromPerson(it) } }
            val people2 = async { api.getPopularPeople(page = 2).results.map { TmdbCardMapper.fromPerson(it) } }

            // Pré-chargement des 7 Mythes officiels (Avatar, Titanic, Pirates 4, The Room, Voyage dans la Lune, Breaking Bad, Squid Game)
            val mythicMovieIds = listOf(19995, 597, 1865, 17473, 775)
            val mythicTvIds = listOf(1396, 93405)

            val mythicMovies = mythicMovieIds.map { id ->
                async { runCatching { TmdbCardMapper.fromMovie(api.getMovieById(id)) }.getOrNull() }
            }
            val mythicSeries = mythicTvIds.map { id ->
                async { runCatching { TmdbCardMapper.fromSeries(api.getSeriesById(id)) }.getOrNull() }
            }

            val allCards = (
                    popMovies1.await() + popMovies2.await() +
                            topMovies1.await() + topMovies2.await() +
                            popSeries.await() + topSeries.await() +
                            people1.await() + people2.await() +
                            mythicMovies.awaitAll().filterNotNull() +
                            mythicSeries.awaitAll().filterNotNull()
                    ).distinctBy { it.id }

            val grouped = allCards.groupBy { it.rarity }
            cachedGachaPool = grouped
            grouped
        }
    }
}