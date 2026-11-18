package com.saturne.cut.data.local

import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lecture des stats précalculées (CineClap/03-stats/calcul-stats.md sections 3 et 5). */
class CardEntityBattleTest {
    private fun entity(mediaType: Int, rarityId: Int = 2, withStats: Boolean = true) = CardEntity(
        id = 7, tmdbId = 70, mediaType = mediaType, title = "Titre", releaseYear = 1999, imagePath = "/x.jpg",
        rarityId = rarityId, notorietyScore = 60.0, voteAverage = null, voteCount = null, mythicTitle = null, mythicDescription = null,
        cost = if (withStats) 2 else null, atk = if (mediaType == MediaTypeCode.PERSON) null else 5, pv = if (mediaType == MediaTypeCode.PERSON) null else 11,
        actorBonus = if (mediaType == MediaTypeCode.PERSON) 6 else null, directorBonus = if (mediaType == MediaTypeCode.PERSON) 8 else null,
        atkShare = 0.5, statsVersion = 1,
    )

    @Test fun movieBecomesFilmWithStoredStats() {
        val def = entity(MediaTypeCode.MOVIE).toBattleDef() as FilmDef
        assertEquals(FilmDef("c7", "Titre", CardRarity.RARE, 2, CardKind.MOVIE, 5, 11), def)
    }

    @Test fun tvBecomesSeries() {
        assertEquals(CardKind.SERIES, (entity(MediaTypeCode.TV).toBattleDef() as FilmDef).kind)
    }

    @Test fun personUsesTheBonusOfTheChosenRole() {
        val actor = entity(MediaTypeCode.PERSON).toBattleDef(CardKind.ACTOR) as PersonDef
        val director = entity(MediaTypeCode.PERSON).toBattleDef(CardKind.DIRECTOR) as PersonDef
        assertEquals(6, actor.bonus)
        assertEquals(CardKind.ACTOR, actor.kind)
        assertEquals(8, director.bonus)
        assertEquals(CardKind.DIRECTOR, director.kind)
    }

    @Test fun cardWithoutStatsHasNoBattleDefinition() {
        assertNull(entity(MediaTypeCode.MOVIE, rarityId = 5, withStats = false).toBattleDef())
    }
}
