package com.saturne.cut.data.remote

import com.saturne.cut.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Largeurs d'affiche TMDB : plateau (w185), main (w342), fiche détaillée (w500). */
enum class TmdbImageSize(val segment: String) { W185("w185"), W342("w342"), W500("w500"), W780("w780") }

object TmdbNetworkClient {

    private const val BASE_URL = "https://api.themoviedb.org/3/"
    private const val IMAGE_BASE_URL = "https://image.tmdb.org/t/p/"

    private val json = Json {
        ignoreUnknownKeys = true // Ignore les champs JSON de TMDB dont on n'a pas besoin
        coerceInputValues = true
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val original = chain.request()
            val key = BuildConfig.TMDB_API_KEY.trim()

            // Supporte automatiquement le Bearer Token (v4) OU l'API Key classique (v3)
            val request = if (key.startsWith("eyJ")) {
                original.newBuilder()
                    .addHeader("Authorization", "Bearer $key")
                    .build()
            } else {
                val url = original.url.newBuilder()
                    .addQueryParameter("api_key", key)
                    .build()
                original.newBuilder().url(url).build()
            }
            chain.proceed(request)
        }
        .build()

    val api: TmdbApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TmdbApiService::class.java)
    }

    /** Construit l'URL complète d'une affiche portrait (500px de large) */
    fun buildPosterUrl(path: String?): String? =
        path?.let { "${IMAGE_BASE_URL}w500$it" }

    /** Affiche à la largeur voulue : évite de décoder du w500 pour une miniature de plateau. */
    fun buildPosterUrl(path: String?, size: TmdbImageSize): String? =
        path?.let { "$IMAGE_BASE_URL${size.segment}$it" }

    /** Construit l'URL complète d'un fond Full Art paysage (780px de large) */
    fun buildBackdropUrl(path: String?): String? =
        path?.let { "${IMAGE_BASE_URL}w780$it" }
}