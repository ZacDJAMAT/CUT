package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.TmdbNetworkClient
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.domain.model.LegendaryInfoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Fournit, dans l'ordre de révélation, les informations affichées pendant l'animation d'une carte légendaire :
 * - Film / Série : type, date de sortie, genre ;
 * - Personnage : type, drapeau du pays de naissance, date de naissance, date de décès (si la personne est décédée).
 *
 * Les détails viennent de TMDB et sont mis en cache en mémoire. Hors-ligne, on retombe sur ce que la carte contient déjà.
 */
object LegendaryInfoRepository {

    private const val NETWORK_TIMEOUT_MS = 4_000L
    private const val NO_BREAK_SPACE = " "

    private val cache = ConcurrentHashMap<String, List<LegendaryInfoItem>>()
    private val dayAndMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)

    suspend fun load(card: CutCardModel): List<LegendaryInfoItem> {
        cache[card.id]?.let { return it }
        val details = withContext(Dispatchers.IO) {
            withTimeoutOrNull(NETWORK_TIMEOUT_MS) { runCatching { fetchDetails(card) }.getOrNull() }
        }
        val typeItem = typeItem(card)
        if (details == null) return listOf(typeItem) + offlineFallback(card)
        return (listOf(typeItem) + details).also { cache[card.id] = it }
    }

    private fun typeItem(card: CutCardModel) = LegendaryInfoItem(
        label = "TYPE",
        value = if (card.kind.isPerson) "Personnage" else card.kind.label
    )

    private fun offlineFallback(card: CutCardModel): List<LegendaryInfoItem> =
        if (card.kind.isPerson || card.subtitle.isNullOrBlank()) emptyList()
        else listOf(LegendaryInfoItem("ANNÉE", card.subtitle))

    private suspend fun fetchDetails(card: CutCardModel): List<LegendaryInfoItem>? {
        val tmdbId = card.tmdbId ?: return null
        val api = TmdbNetworkClient.api
        return when (card.kind) {
            CardKind.MOVIE -> {
                val d = api.getMovieDetails(tmdbId)
                listOfNotNull(
                    dateItem("SORTIE", d.releaseDate),
                    formatGenres(d.genres.map { it.name })
                )
            }
            CardKind.SERIES -> {
                val d = api.getSeriesDetails(tmdbId)
                listOfNotNull(
                    dateItem("SORTIE", d.firstAirDate),
                    formatGenres(d.genres.map { it.name })
                )
            }
            CardKind.ACTOR, CardKind.DIRECTOR -> {
                val d = api.getPersonDetails(tmdbId)
                listOfNotNull(
                    d.placeOfBirth?.let(::countryCodeOf)?.let { LegendaryInfoItem("PAYS", flagEmoji(it), isFlag = true) },
                    dateItem("NAISSANCE", d.birthday),
                    dateItem("DÉCÈS", d.deathday)
                )
            }
        }
    }

    /** Date complète pour la carte, année seule pour la pellicule qui défile. */
    private fun dateItem(label: String, iso: String?): LegendaryInfoItem? {
        val full = formatDate(iso) ?: return null
        val year = full.takeLast(4).takeIf { it.length == 4 && it.all(Char::isDigit) } ?: full
        return LegendaryInfoItem(label, full, shortValue = year)
    }

    /**
     * « 14 octobre 1994 ». L'année est toujours là et reste collée au mois (espace insécable) :
     * un retour à la ligne ne peut pas la séparer ni la faire disparaître.
     */
    private fun formatDate(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        val date = runCatching { LocalDate.parse(iso) }.getOrNull()
            ?: return iso.take(4).takeIf { it.length == 4 && it.all(Char::isDigit) } ?: iso
        return date.format(dayAndMonthFormatter) + NO_BREAK_SPACE + date.year
    }

    /** Deux genres maximum pour tenir sur la carte. */
    private fun formatGenres(names: List<String>): LegendaryInfoItem? =
        names.take(2).takeIf { it.isNotEmpty() }?.let { LegendaryInfoItem("GENRE", it.joinToString(" · ")) }

    // TMDB renvoie un lieu libre en anglais (« Brooklyn, New York, USA ») : le pays est le dernier segment.
    private val countryAliases = mapOf(
        "usa" to "US", "u.s.a." to "US", "us" to "US", "united states" to "US",
        "uk" to "GB", "england" to "GB", "scotland" to "GB", "wales" to "GB", "northern ireland" to "GB",
        "united states of america" to "US", "great britain" to "GB", "czech republic" to "CZ",
        "czechoslovakia" to "CZ", "turkey" to "TR", "ivory coast" to "CI", "west germany" to "DE",
        "soviet union" to "RU", "russia" to "RU", "south korea" to "KR", "republic of ireland" to "IE",
    )
    private val countriesByEnglishName: Map<String, String> by lazy {
        Locale.getISOCountries().associateBy { Locale("", it).getDisplayCountry(Locale.ENGLISH).lowercase() }
    }

    private fun countryCodeOf(placeOfBirth: String): String? {
        val key = placeOfBirth.substringAfterLast(',').trim().lowercase()
        if (key.isEmpty()) return null
        return countryAliases[key] ?: countriesByEnglishName[key]
    }

    /** Code ISO « FR » -> emoji 🇫🇷 (deux indicateurs régionaux). */
    private fun flagEmoji(code: String): String =
        code.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")
}
