package com.saturne.cut.data.remote

import com.saturne.cut.data.remote.dto.TmdbMovieDto
import com.saturne.cut.data.remote.dto.TmdbPageResponse
import com.saturne.cut.data.remote.dto.TmdbPersonDto
import com.saturne.cut.data.remote.dto.TmdbTvDto
import retrofit2.http.GET
import retrofit2.http.Query

interface TmdbApiService {

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbMovieDto>

    @GET("tv/popular")
    suspend fun getPopularSeries(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbTvDto>

    @GET("person/popular")
    suspend fun getPopularPeople(
        @Query("language") language: String = "fr-FR",
        @Query("page") page: Int = 1
    ): TmdbPageResponse<TmdbPersonDto>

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
}