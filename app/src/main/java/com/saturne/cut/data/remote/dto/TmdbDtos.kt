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

// Fiches complètes de l'aperçu d'une carte (un seul appel par carte grâce à `append_to_response`)

@Serializable
data class TmdbNameDto(val name: String = "")

@Serializable
data class TmdbCreatorDto(val name: String = "", @SerialName("profile_path") val profilePath: String? = null)

@Serializable
data class TmdbMovieSheetDto(
    val overview: String? = null,
    val tagline: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    val runtime: Int? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    @SerialName("belongs_to_collection") val collection: TmdbNameDto? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    val credits: TmdbMovieCreditsDto = TmdbMovieCreditsDto()
)

@Serializable
data class TmdbMovieCreditsDto(
    val cast: List<TmdbCastDto> = emptyList(),
    val crew: List<TmdbCrewDto> = emptyList()
)

@Serializable
data class TmdbCastDto(
    val name: String = "",
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null
)

@Serializable
data class TmdbCrewDto(
    val name: String = "",
    val job: String? = null,
    @SerialName("profile_path") val profilePath: String? = null
)

@Serializable
data class TmdbTvSheetDto(
    val overview: String? = null,
    val tagline: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("last_air_date") val lastAirDate: String? = null,
    val status: String? = null,
    @SerialName("number_of_seasons") val seasons: Int? = null,
    @SerialName("number_of_episodes") val episodes: Int? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val networks: List<TmdbNameDto> = emptyList(),
    @SerialName("created_by") val creators: List<TmdbCreatorDto> = emptyList(),
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("aggregate_credits") val credits: TmdbTvCreditsDto = TmdbTvCreditsDto()
)

@Serializable
data class TmdbTvCreditsDto(val cast: List<TmdbTvCastDto> = emptyList())

@Serializable
data class TmdbTvCastDto(
    val name: String = "",
    val roles: List<TmdbRoleDto> = emptyList(),
    @SerialName("profile_path") val profilePath: String? = null
)

@Serializable
data class TmdbRoleDto(val character: String? = null)

@Serializable
data class TmdbPersonSheetDto(
    val biography: String? = null,
    val birthday: String? = null,
    val deathday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null,
    @SerialName("combined_credits") val credits: TmdbPersonCreditsDto = TmdbPersonCreditsDto()
)

@Serializable
data class TmdbPersonCreditsDto(
    val cast: List<TmdbWorkDto> = emptyList(),
    val crew: List<TmdbWorkDto> = emptyList()
)

/** Une participation d'une personne à un film (`title`) ou une série (`name`). */
@Serializable
data class TmdbWorkDto(
    val title: String? = null,
    val name: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_count") val voteCount: Int = 0,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int> = emptyList(),
    val character: String? = null,
    val job: String? = null
)
