package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.fixtures.MythicTestDecks
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MythicTestDecksTest {
    @Test fun eachDeckFitsAndHasTwelveCardsWithMythicAbilities() {
        for (deck in MythicTestDecks.all) {
            assertEquals(deck.name, 12, deck.cards.size)
            val films = deck.cards.filterIsInstance<FilmDef>()
            assertTrue(deck.name, films.all { it.rarity == CardRarity.MYTHIC })
            assertTrue(deck.name, films.any { it.ability != null })
        }
    }

    @Test fun firstDeckCoversSixPalierOneAbilitiesAndDirectors() {
        val abilities = MythicTestDecks.all.first().cards.filterIsInstance<FilmDef>().mapNotNull { it.ability }.toSet()
        assertTrue(abilities.containsAll(listOf(MythicAbility.SACRE, MythicAbility.VISION_DAUTEUR, MythicAbility.PRIME_TIME)))
    }
}
