package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.data.remote.dto.TmdbMovieDto
import com.saturne.cut.data.remote.dto.TmdbPersonDto
import com.saturne.cut.data.remote.dto.TmdbTvDto
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

object TmdbCardMapper {

    private const val M = 500.0
    private const val C = 6.5

    // Liste des IDs TMDB correspondant aux cartes Mythes officielles
    private val MYTHIC_RECORDS = mapOf(
        "movie_19995" to "Plus grand succès du box-office mondial", // Avatar
        "movie_597" to "Record absolu de 11 Oscars",                // Titanic
        "movie_1865" to "Budget de production record",              // Pirates des Caraïbes 4
        "movie_17473" to "Le nanar le plus culte de l'histoire",    // The Room
        "movie_775" to "Origines de la science-fiction",            // Le Voyage dans la lune
        "tv_1396" to "Série la mieux notée au Guinness",            // Breaking Bad
        "tv_93405" to "Plus gros démarrage streaming"               // Squid Game
    )

    private fun bayesianWeightedRating(rating: Double, votes: Int): Double {
        return (votes / (votes + M)) * rating + (M / (votes + M)) * C
    }

    private fun computeRarity(kind: CardKind, quality: Double, votes: Int, hasRecord: Boolean): CardRarity {
        if (hasRecord) return CardRarity.MYTHIC

        val voteScale = when (kind) {
            CardKind.MOVIE -> 1.0
            CardKind.SERIES -> 0.3
            CardKind.ACTOR, CardKind.DIRECTOR -> 0.5
        }
        val qualityOffset = when (kind) {
            CardKind.ACTOR -> 0.15
            CardKind.DIRECTOR -> 0.20
            else -> 0.0
        }

        return when {
            quality >= 8.0 + qualityOffset && votes >= 6000 * voteScale -> CardRarity.LEGENDARY
            quality >= 7.4 + qualityOffset && votes >= 2000 * voteScale -> CardRarity.EPIC
            quality >= 6.8 + qualityOffset && votes >= 500 * voteScale -> CardRarity.RARE
            else -> CardRarity.COMMON
        }
    }

    fun fromMovie(dto: TmdbMovieDto): CutCardModel {
        val record = MYTHIC_RECORDS["movie_${dto.id}"]
        val quality = bayesianWeightedRating(dto.voteAverage, dto.voteCount)
        return CutCardModel(
            id = "movie_${dto.id}",
            name = dto.title,
            kind = CardKind.MOVIE,
            rarity = computeRarity(CardKind.MOVIE, quality, dto.voteCount, record != null),
            imageUrl = TmdbNetworkClient.buildPosterUrl(dto.posterPath),
            backdropUrl = TmdbNetworkClient.buildBackdropUrl(dto.backdropPath),
            subtitle = dto.releaseDate?.take(4), // Garde uniquement l'année (ex: "2014")
            mythRecord = record
        )
    }

    fun fromSeries(dto: TmdbTvDto): CutCardModel {
        val record = MYTHIC_RECORDS["tv_${dto.id}"]
        val quality = bayesianWeightedRating(dto.voteAverage, dto.voteCount)
        return CutCardModel(
            id = "tv_${dto.id}",
            name = dto.name,
            kind = CardKind.SERIES,
            rarity = computeRarity(CardKind.SERIES, quality, dto.voteCount, record != null),
            imageUrl = TmdbNetworkClient.buildPosterUrl(dto.posterPath),
            backdropUrl = TmdbNetworkClient.buildBackdropUrl(dto.backdropPath),
            subtitle = dto.firstAirDate?.take(4),
            mythRecord = record
        )
    }

    fun fromPerson(dto: TmdbPersonDto): CutCardModel {
        val kind = if (dto.department == "Directing") CardKind.DIRECTOR else CardKind.ACTOR
        val works = dto.knownFor
        val quality = if (works.isNotEmpty()) {
            works.map { bayesianWeightedRating(it.voteAverage, it.voteCount) }.average()
        } else C
        val totalVotes = works.sumOf { it.voteCount }
        val knownForTitles = works.mapNotNull { it.title ?: it.name }.take(2).joinToString(", ")

        return CutCardModel(
            id = "person_${dto.id}",
            name = dto.name,
            kind = kind,
            rarity = computeRarity(kind, quality, totalVotes, false),
            imageUrl = TmdbNetworkClient.buildPosterUrl(dto.profilePath),
            subtitle = knownForTitles.ifEmpty { null }
        )
    }
}