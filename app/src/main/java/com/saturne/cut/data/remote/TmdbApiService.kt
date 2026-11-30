package com.saturne.cut.data.remote

import com.saturne.cut.data.remote.dto.TmdbMovieDetailsDto
import com.saturne.cut.data.remote.dto.TmdbMovieDto
import com.saturne.cut.data.remote.dto.TmdbPersonDetailsDto
import com.saturne.cut.data.remote.dto.TmdbTvDetailsDto
import com.saturne.cut.data.remote.dto.TmdbPageResponse
import com.saturne.cut.data.remote.dto.TmdbPersonDto
import com.saturne.cut.data.remote.dto.TmdbTvDto
import com.saturne.cut.data.remote.dto.TmdbMovieSheetDto
import com.saturne.cut.data.remote.dto.TmdbPersonSheetDto
import com.saturne.cut.data.remote.dto.TmdbTvSheetDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbMovieDto>

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbMovieDto>

    @GET("movie/{movie_id}")
    suspend fun getMovieById(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "fr-FR"
    ): TmdbMovieDto

    @GET("tv/popular")
    suspend fun getPopularSeries(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbTvDto>

    @GET("tv/top_rated")
    suspend fun getTopRatedSeries(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbTvDto>

    @GET("tv/{series_id}")
    suspend fun getSeriesById(
        @Path("series_id") seriesId: Int,
        @Query("language") language: String = "fr-FR"
    ): TmdbTvDto

    @GET("person/popular")
    suspend fun getPopularPeople(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbPersonDto>

    @GET("movie/{movie_id}")
    suspend fun getMovieDetails(
        @Path("movie_id") movieId: Int,
        @Query("language") language: String = "fr-FR"
    ): TmdbMovieDetailsDto

    @GET("tv/{series_id}")
    suspend fun getSeriesDetails(
        @Path("series_id") seriesId: Int,
        @Query("language") language: String = "fr-FR"
    ): TmdbTvDetailsDto

    @GET("person/{person_id}")
    suspend fun getPersonDetails(
        @Path("person_id") personId: Int,
        @Query("language") language: String = "fr-FR"
    ): TmdbPersonDetailsDto

    @GET("search/movie")
    suspend fun searchMovies(
        @Query("query") query: String,
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbMovieDto>

    @GET("search/tv")
    suspend fun searchSeries(
        @Query("query") query: String,
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbTvDto>

    @GET("search/person")
    suspend fun searchPeople(
        @Query("query") query: String,
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbPersonDto>

    @GET("movie/{movie_id}")
    suspend fun getMovieSheet(
        @Path("movie_id") id: Int,
        @Query("append_to_response") append: String = "credits",
        @Query("language") language: String = "fr-FR"
    ): TmdbMovieSheetDto

    @GET("tv/{series_id}")
    suspend fun getTvSheet(
        @Path("series_id") id: Int,
        @Query("append_to_response") append: String = "aggregate_credits",
        @Query("language") language: String = "fr-FR"
    ): TmdbTvSheetDto

    @GET("person/{person_id}")
    suspend fun getPersonSheet(
        @Path("person_id") id: Int,
        @Query("append_to_response") append: String = "combined_credits",
        @Query("language") language: String = "fr-FR"
    ): TmdbPersonSheetDto
}
