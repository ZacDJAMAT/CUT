package com.saturne.cut.data.repository

import com.saturne.cut.data.remote.dto.TmdbCrewDto
import com.saturne.cut.data.remote.dto.TmdbMovieCreditsDto
import com.saturne.cut.data.remote.dto.TmdbMovieSheetDto
import com.saturne.cut.data.remote.dto.TmdbPersonCreditsDto
import com.saturne.cut.data.remote.dto.TmdbPersonSheetDto
import com.saturne.cut.data.remote.dto.TmdbWorkDto
import com.saturne.cut.domain.model.CardCredit
import com.saturne.cut.domain.model.CardSection
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardDetailsMapperTest {

    @Test
    fun runtimeIsReadable() {
        assertEquals("2 h 05", formatRuntime(125))
        assertEquals("52 min", formatRuntime(52))
        assertNull(formatRuntime(0))
    }

    @Test
    fun movieSheetKeepsDirectorAndDropsBlankTexts() {
        val details = TmdbMovieSheetDto(
            overview = " ",
            releaseDate = "1994-09-10",
            runtime = 154,
            credits = TmdbMovieCreditsDto(crew = listOf(TmdbCrewDto("Quentin Tarantino", "Director"), TmdbCrewDto("Autre", "Editor"))),
        ).toCardDetails()

        assertEquals(listOf("10 septembre 1994", "2 h 34"), details.headline)
        assertEquals(listOf(CardSection.People("Réalisation", listOf(CardCredit("Quentin Tarantino")))), details.sections)
        assertNull(details.tagline)
    }

    @Test
    fun personWorksSkipAppearancesAndGiveBackdrop() {
        val details = TmdbPersonSheetDto(
            birthday = "1963-03-27",
            credits = TmdbPersonCreditsDto(
                cast = listOf(
                    TmdbWorkDto(name = "Talk-show", voteCount = 900, genreIds = listOf(10767), backdropPath = "/talk.jpg"),
                    TmdbWorkDto(title = "Documentaire", voteCount = 800, character = "Self", backdropPath = "/self.jpg"),
                    TmdbWorkDto(title = "Petit", voteCount = 5, backdropPath = "/petit.jpg"),
                    TmdbWorkDto(title = "Grand", releaseDate = "1994-01-01", voteCount = 500, backdropPath = "/grand.jpg"),
                ),
            ),
        ).toCardDetails(director = false, today = LocalDate.of(2026, 3, 26))

        val works = details.sections.filterIsInstance<CardSection.Works>().single()
        assertEquals(listOf(CardCredit("Grand", "1994"), CardCredit("Petit")), works.works)
        assertEquals("/grand.jpg", details.backdropPath)
        assertEquals(CardSection.Lines("Naissance", listOf("27 mars 1963 (62 ans)")), details.sections.first())
    }
}
