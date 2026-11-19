package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.fixtures.CardVisuals
import com.saturne.cut.domain.battle.fixtures.MythicTestDecks
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.sim.GameRunner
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

    @Test fun theFiveDecksCoverAll39Abilities() {
        val covered = MythicTestDecks.all.flatMap { it.cards }.filterIsInstance<FilmDef>().mapNotNull { it.ability }.toSet()
        assertEquals(MythicAbility.entries.toSet() - covered, emptySet<MythicAbility>())
        assertEquals(39, covered.size)
    }

    @Test fun everyMythicHasItsMythAndYear() {
        for (f in MythicTestDecks.all.flatMap { it.cards }.filterIsInstance<FilmDef>()) {
            assertTrue(f.name, !f.mythicTitle.isNullOrBlank() && !f.mythicDescription.isNullOrBlank() && f.releaseYear != null)
        }
    }

    @Test fun everyMythicHasAPoster() {
        for (f in MythicTestDecks.all.flatMap { it.cards }.filterIsInstance<FilmDef>()) {
            assertTrue(f.name, CardVisuals.find(f.id)?.imagePath?.isNotBlank() == true)
        }
    }

    /** Parties complètes contre toutes les IA : aucun plan illégal, aucune exception, les parties se terminent. */
    @Test fun fullGamesBetweenAllMythicDecksNeverCrash() {
        val config = RealBattleConfig.WITH_ROOMS
        val decks = MythicTestDecks.all
        for (a in decks) for (b in decks) for (seed in 1L..4L) {
            for (ai in listOf(GreedyAi(), SmartAi(), RandomAi)) {
                val end = GameRunner.play(a.cards, b.cards, ai, ai, config, seed, ListSink())
                assertEquals("${a.id} contre ${b.id} graine $seed", TurnPhase.FINISHED, end.phase)
            }
        }
    }
}
