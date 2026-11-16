package com.saturne.cut.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TmdbPageResponse<T>(
    val page: Int = 1,
    val results: List<T> = emptyList()
)

@Serializable
data class TmdbMovieDto(
    val id: Int,
    val title: String,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0
)

@Serializable
data class TmdbTvDto(
    val id: Int,
    val name: String,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0
)

@Serializable
data class TmdbPersonDto(
    val id: Int,
    val name: String,
    @SerialName("known_for_department") val department: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for") val knownFor: List<TmdbKnownForDto> = emptyList()
)

@Serializable
data class TmdbMovieDetailsDto(
    @SerialName("release_date") val releaseDate: String? = null,
    val genres: List<TmdbGenreDto> = emptyList()
)

@Serializable
data class TmdbGenreDto(val name: String)

@Serializable
data class TmdbTvDetailsDto(
    @SerialName("first_air_date") val firstAirDate: String? = null,
    val genres: List<TmdbGenreDto> = emptyList()
)

@Serializable
data class TmdbPersonDetailsDto(
    val birthday: String? = null,
    val deathday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null
)

@Serializable
data class TmdbKnownForDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0
)