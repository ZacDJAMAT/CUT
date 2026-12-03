package com.saturne.cut.tools.ai

import com.saturne.cut.data.local.toDeckCard
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.deck.DeckRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Garde-fous du banc d'essai des IA (CineClap/05-architecture/plan-ia.md, lot 0). */
class AiBenchTest {
    private val decks = AiBenchDecks.load()

    /** composition-decks.md : structure imposée, 1 mythique au plus. */
    @Test fun benchDecksFollowTheDeckStructure() {
        var mythic = 0
        var linked = 0
        var saga = 0
        repeat(SAMPLES) { seed ->
            val deck = decks.draw(Random(seed))
            assertTrue(DeckRules.layout(deck.map { it.toDeckCard()!! }).isComplete)
            val battle = decks.battle(deck)
            if (battle.any { it is FilmDef && it.ability != null }) mythic++
            if (battle.any { it is PersonDef && it.castingLinks.isNotEmpty() }) linked++
            if (battle.filterIsInstance<FilmDef>().mapNotNull { it.sagaId }.groupBy { it }.any { it.value.size >= 2 }) saga++
        }
        assertTrue("mythiques : $mythic", mythic in SAMPLES / 3..SAMPLES * 2 / 3)
        assertTrue("decks avec un lien de casting : $linked", linked > SAMPLES / 2)
        assertTrue("decks avec une saga : $saga", saga > SAMPLES / 10)
    }

    /** mythiques.md : les 39 mythiques de la base ont leur capacité dans les decks du banc. */
    @Test fun everyMythicHasItsAbility() {
        val abilities = decks.battle(decks.mythics).map { (it as FilmDef).ability }
        assertEquals(MythicAbility.entries.toSet(), abilities.toSet())
    }

    @Test fun duelIsDeterministic_andAllPlansAreLegal() {
        fun run() = AiBench.duel(decks, GreedyAi(), RandomAi, RealBattleConfig.WITH_ROOMS, pairs = 40)
        val first = run()
        assertEquals(first.score, run().score, 0.0)
        assertEquals(160, first.games)
    }

    /** plan-ia.md, lot 1 : aucun plan refusé, toutes salles et mythiques confondues ([AiBench.play] échoue sur un refus). */
    @Test fun strategistAi_staysLegalWithEveryRoom() {
        val result = AiBench.duel(decks, StrategistAi(), StrategistAi(), RealBattleConfig.WITH_ROOMS, pairs = 100)
        assertEquals(RealBattleConfig.ENABLED_ROOM_EFFECTS, result.byRoom.keys)
    }

    private companion object { const val SAMPLES = 300 }
}
