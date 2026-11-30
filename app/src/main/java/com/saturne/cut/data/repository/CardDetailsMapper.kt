package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.dto.TmdbMovieSheetDto
import com.saturne.cut.data.remote.dto.TmdbPersonSheetDto
import com.saturne.cut.data.remote.dto.TmdbTvSheetDto
import com.saturne.cut.data.remote.dto.TmdbWorkDto
import com.saturne.cut.domain.model.CardCredit
import com.saturne.cut.domain.model.CardDetails
import com.saturne.cut.domain.model.CardSection
import com.saturne.cut.domain.model.CutCardModel
import java.time.LocalDate
import java.time.Period
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val MAX_CREDITS = 9
private const val MAX_GENRES = 3

/** Journaux, téléréalité et talk-shows : des apparitions, pas des œuvres par lesquelles on connaît quelqu'un. */
private val APPEARANCE_GENRES = setOf(10763, 10764, 10767)

private val fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

private fun parseDate(iso: String?): LocalDate? = iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

private fun formatDate(iso: String?): String? = parseDate(iso)?.format(fullDate)

private fun String?.orNullIfBlank(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

/** « 2 h 34 », « 52 min ». */
internal fun formatRuntime(minutes: Int?): String? = when {
    minutes == null || minutes <= 0 -> null
    minutes < 60 -> "$minutes min"
    else -> "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')}"
}

/** Ligne(s) courtes d'une rubrique, ou pas de rubrique s'il n'y a rien à dire. */
private fun lines(title: String, values: List<String?>): CardSection? =
    values.mapNotNull { it.orNullIfBlank() }.distinct().takeIf { it.isNotEmpty() }?.let { CardSection.Lines(title, it) }

private fun story(title: String, text: String?): CardSection? = text.orNullIfBlank()?.let { CardSection.Story(title, it) }

private fun people(title: String, people: List<CardCredit>): CardSection? =
    people.filter { it.name.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { CardSection.People(title, it) }

internal fun TmdbMovieSheetDto.toCardDetails() = CardDetails(
    headline = listOfNotNull(formatDate(releaseDate), formatRuntime(runtime)),
    tagline = tagline.orNullIfBlank(),
    genres = genres.map { it.name }.take(MAX_GENRES),
    sections = listOfNotNull(
        story("Synopsis", overview),
        people("Réalisation", credits.crew.filter { it.job == "Director" }.map { CardCredit(it.name, imagePath = it.profilePath) }),
        people("Casting", credits.cast.take(MAX_CREDITS).map { CardCredit(it.name, it.character.orNullIfBlank(), it.profilePath) }),
        lines("Scénario", credits.crew.filter { it.job == "Screenplay" || it.job == "Writer" }.map { it.name }.distinct().take(3)),
        lines("Musique", credits.crew.filter { it.job == "Original Music Composer" }.map { it.name }.take(2)),
        lines("Saga", listOf(collection?.name)),
    ),
    backdropPath = backdropPath,
)

internal fun TmdbTvSheetDto.toCardDetails(): CardDetails {
    val firstYear = parseDate(firstAirDate)?.year
    val lastYear = parseDate(lastAirDate)?.year
    val ended = status == "Ended" || status == "Canceled"
    val years = when {
        firstYear == null -> null
        !ended -> "Depuis $firstYear"
        lastYear == null || lastYear == firstYear -> "$firstYear"
        else -> "$firstYear – $lastYear"
    }
    val length = listOfNotNull(
        seasons?.takeIf { it > 0 }?.let { if (it > 1) "$it saisons" else "1 saison" },
        episodes?.takeIf { it > 0 }?.let { if (it > 1) "$it épisodes" else "1 épisode" },
    ).joinToString(", ").orNullIfBlank()
    return CardDetails(
        headline = listOfNotNull(years, length),
        tagline = tagline.orNullIfBlank(),
        genres = genres.map { it.name }.take(MAX_GENRES),
        sections = listOfNotNull(
            story("Synopsis", overview),
            people("Création", creators.map { CardCredit(it.name, imagePath = it.profilePath) }),
            people("Casting", credits.cast.take(MAX_CREDITS).map { CardCredit(it.name, it.roles.firstOrNull()?.character.orNullIfBlank(), it.profilePath) }),
            lines("Diffusion", networks.map { it.name }.take(2)),
        ),
        backdropPath = backdropPath,
    )
}

/** [today] sert à l'âge d'une personne vivante. */
internal fun TmdbPersonSheetDto.toCardDetails(director: Boolean, today: LocalDate = LocalDate.now()): CardDetails {
    val works = (if (director) credits.crew.filter { it.job == "Director" } else credits.cast)
        .filter { work -> work.genreIds.none { it in APPEARANCE_GENRES } && !work.isSelfAppearance() }
        .sortedByDescending { it.voteCount }
        .distinctBy { it.displayTitle() }
        .filter { it.displayTitle() != null }
    val born = parseDate(birthday)
    val died = parseDate(deathday)
    val age = born?.let { Period.between(it, died ?: today).years }
    val shown = works.take(MAX_CREDITS).map { work ->
        val year = parseDate(work.releaseDate ?: work.firstAirDate)?.year
        CardCredit(work.displayTitle()!!, year?.toString(), work.posterPath)
    }
    return CardDetails(
        headline = listOf(if (director) "Réalisation" else "Interprétation"),
        sections = listOfNotNull(
            lines("Naissance", listOf(born?.let { it.format(fullDate) + if (died == null) " ($age ans)" else "" }, placeOfBirth)),
            lines("Décès", listOf(died?.let { it.format(fullDate) + (age?.let { years -> " ($years ans)" } ?: "") })),
            story("Biographie", biography),
            shown.takeIf { it.isNotEmpty() }?.let { CardSection.Works(if (director) "Réalisations" else "Connu pour", it) },
        ),
        backdropPath = works.firstNotNullOfOrNull { it.backdropPath },
    )
}

private fun TmdbWorkDto.displayTitle(): String? = (title ?: name).orNullIfBlank()

private fun TmdbWorkDto.isSelfAppearance(): Boolean {
    val role = character?.lowercase() ?: return false
    return role.startsWith("self") || role.startsWith("himself") || role.startsWith("herself")
}

/** Ce que la base locale sait d'une carte, affiché en attendant TMDB ou hors ligne. */
internal fun localCardDetails(card: CutCardModel): CardDetails =
    if (card.kind.isPerson) {
        CardDetails(
            sections = listOfNotNull(
                lines("Naissance", listOf(formatDate(card.birthDate), card.birthPlace)),
                lines("Décès", listOf(formatDate(card.deathDate))),
            ),
        )
    } else {
        CardDetails(
            headline = listOfNotNull(formatDate(card.releaseDate) ?: card.subtitle.orNullIfBlank()),
            genres = card.genres.take(MAX_GENRES),
        )
    }
