package com.saturne.cut.data.local

import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Lecture des stats précalculées (CineClap/03-stats/calcul-stats.md sections 3 et 5) et des liens de casting réels
 * (CineClap/02-regles/regles-combat.md section 5).
 */
class CardEntityBattleTest {
    private fun entity(
        mediaType: Int, rarityId: Int = 2, withStats: Boolean = true, personRole: Int? = null, sagaId: Int? = null,
    ) = CardEntity(
        id = 7, tmdbId = 70, mediaType = mediaType, title = "Titre", releaseYear = 1999, imagePath = "/x.jpg",
        rarityId = rarityId, notorietyScore = 60.0, voteAverage = null, voteCount = null, mythicTitle = null, mythicDescription = null,
        cost = if (withStats) 2 else null, atk = if (mediaType == MediaTypeCode.PERSON) null else 5, pv = if (mediaType == MediaTypeCode.PERSON) null else 11,
        actorBonus = if (mediaType == MediaTypeCode.PERSON) 6 else null, directorBonus = if (mediaType == MediaTypeCode.PERSON) 8 else null,
        atkShare = 0.5, statsVersion = 1, personRole = personRole, sagaId = sagaId,
    )

    @Test fun movieBecomesFilmWithStoredStats() {
        val def = entity(MediaTypeCode.MOVIE).toBattleDef() as FilmDef
        assertEquals(FilmDef("c7", "Titre", CardRarity.RARE, 2, CardKind.MOVIE, 5, 11, releaseYear = 1999), def)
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

    @Test fun personDefaultsToItsStoredSpecialtyThenToActor() {
        val director = entity(MediaTypeCode.PERSON, personRole = PersonRoleCode.DIRECTOR).toBattleDef() as PersonDef
        val actor = entity(MediaTypeCode.PERSON, personRole = PersonRoleCode.ACTOR).toBattleDef() as PersonDef
        val unknown = entity(MediaTypeCode.PERSON).toBattleDef() as PersonDef
        assertEquals(CardKind.DIRECTOR to 8, director.kind to director.bonus)
        assertEquals(CardKind.ACTOR to 6, actor.kind to actor.bonus)
        assertEquals(CardKind.ACTOR, unknown.kind)
        // Un rôle explicite l'emporte sur la spécialité stockée.
        assertEquals(CardKind.ACTOR, (entity(MediaTypeCode.PERSON, personRole = PersonRoleCode.DIRECTOR).toBattleDef(CardKind.ACTOR) as PersonDef).kind)
    }

    @Test fun castingWorkIdsBecomeCastingLinksOfBattleIds() {
        val person = entity(MediaTypeCode.PERSON).toBattleDef(castingWorkIds = listOf(3, 12)) as PersonDef
        assertEquals(setOf("c3", "c12"), person.castingLinks)
        assertEquals(emptySet<String>(), (entity(MediaTypeCode.PERSON).toBattleDef() as PersonDef).castingLinks)
        // Sans effet pour un film ou une série.
        assertEquals(
            FilmDef("c7", "Titre", CardRarity.RARE, 2, CardKind.MOVIE, 5, 11, releaseYear = 1999),
            entity(MediaTypeCode.MOVIE).toBattleDef(castingWorkIds = listOf(3)),
        )
    }

    @Test fun filmKeepsItsSagaId() {
        assertEquals(119, (entity(MediaTypeCode.MOVIE, sagaId = 119).toBattleDef() as FilmDef).sagaId)
        assertNull((entity(MediaTypeCode.MOVIE).toBattleDef() as FilmDef).sagaId)
    }

    @Test fun cardWithoutStatsHasNoBattleDefinition() {
        assertNull(entity(MediaTypeCode.MOVIE, rarityId = 5, withStats = false).toBattleDef())
    }
}
