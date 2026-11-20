package com.saturne.cut.data.repository

import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.domain.model.LegendaryInfoItem
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Fournit, dans l'ordre de révélation, les informations affichées pendant l'animation d'une carte légendaire :
 * - Film / Série : type, date de sortie, genre ;
 * - Personnage : type, drapeau du pays de naissance, date de naissance, date de décès (si la personne est décédée).
 *
 * Tout vient de la base locale (colonnes de `cards`, remplies par `tools/data_pipeline/enrich_card_details.py`) :
 * l'ouverture d'un pack ne fait aucun appel réseau, seules les images sont téléchargées.
 */
object LegendaryInfoRepository {

    private const val NO_BREAK_SPACE = " "

    private val dayAndMonthFormatter = DateTimeFormatter.ofPattern("d MMMM", Locale.FRENCH)

    // Gardé suspendu : les appelants le lancent dans des coroutines (préchargement et séquence de révélation)
    @Suppress("RedundantSuspendModifier")
    suspend fun load(card: CutCardModel): List<LegendaryInfoItem> =
        listOf(typeItem(card)) + if (card.kind.isPerson) personItems(card) else workItems(card)

    private fun typeItem(card: CutCardModel) = LegendaryInfoItem(
        label = "TYPE",
        value = if (card.kind.isPerson) "Personnage" else card.kind.label
    )

    /** Film / série : sortie et genres ; sans date complète en base, on garde l'année de la carte. */
    private fun workItems(card: CutCardModel): List<LegendaryInfoItem> = listOfNotNull(
        dateItem("SORTIE", card.releaseDate)
            ?: card.subtitle?.takeIf { it.isNotBlank() }?.let { LegendaryInfoItem("ANNÉE", it) },
        formatGenres(card.genres),
    )

    private fun personItems(card: CutCardModel): List<LegendaryInfoItem> = listOfNotNull(
        card.birthPlace?.let(::countryCodeOf)?.let { LegendaryInfoItem("PAYS", flagEmoji(it), isFlag = true) },
        dateItem("NAISSANCE", card.birthDate),
        dateItem("DÉCÈS", card.deathDate),
    )

    /** Date complète pour la carte, année seule pour la pellicule qui défile. */
    private fun dateItem(label: String, iso: String?): LegendaryInfoItem? {
        val full = formatDate(iso) ?: return null
        val year = full.takeLast(4).asYearOrNull() ?: full
        return LegendaryInfoItem(label, full, shortValue = year)
    }

    /**
     * « 14 octobre 1994 ». L'année est toujours là et reste collée au mois (espace insécable) :
     * un retour à la ligne ne peut pas la séparer ni la faire disparaître.
     */
    private fun formatDate(iso: String?): String? {
        if (iso.isNullOrBlank()) return null
        val date = runCatching { LocalDate.parse(iso) }.getOrNull()
            ?: return iso.take(4).asYearOrNull() ?: iso
        return date.format(dayAndMonthFormatter) + NO_BREAK_SPACE + date.year
    }

    private fun String.asYearOrNull(): String? = takeIf { it.length == 4 && it.all(Char::isDigit) }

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
