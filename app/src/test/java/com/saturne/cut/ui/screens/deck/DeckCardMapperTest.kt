package com.saturne.cut.ui.screens.deck

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.ui.components.battle.StatKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeckCardMapperTest {
    private val filmItem = DeckPreviewData.films[0]
    private val actorItem = DeckPreviewData.persons[2]
    private val film = DeckDetailEntry(
        filmItem, FilmDef("c1", filmItem.title, filmItem.rarity, 1, CardKind.MOVIE, 4, 12), 2022,
    )
    private val actor = DeckDetailEntry(
        actorItem, PersonDef("c13", actorItem.title, actorItem.rarity, 3, CardKind.ACTOR, 5, setOf("c1")), null,
    )

    @Test fun anActorShowsAnAttackBonusAndADirectorAHealthBonus() {
        assertEquals(5, actorItem.toFace().atk)
        assertEquals(StatKind.ATK, actorItem.toFace().personBonus?.stat)
        val director = DeckPreviewData.persons[0].toFace()
        assertEquals(7, director.pv)
        assertEquals(StatKind.PV, director.personBonus?.stat)
    }

    /** CineClap/02-regles/regles-combat.md : un lien de casting double le bonus. */
    @Test fun castingLinksOfTheDeckAreListedWithTheDoubledBonus() {
        val detail = deckCardDetail(film, listOf(actor), DECK_LOCATION, BattleConfig())
        val link = detail.castingLinks.single()
        assertEquals(actorItem.title, link.title)
        assertEquals(10, link.badges.single().value)
        assertEquals(actorItem.title, detail.castingLinks.single().title)
        assertEquals(filmItem.title, deckCardDetail(actor, listOf(film), null, BattleConfig()).castingLinks.single().title)
    }

    @Test fun aCardWithoutSagaOrAbilityHasNeitherSection() {
        val detail = deckCardDetail(film, emptyList(), null, BattleConfig())
        assertNull(detail.saga)
        assertNull(detail.mythic)
        assertEquals(emptyList<Any>(), detail.castingLinks)
    }
}
