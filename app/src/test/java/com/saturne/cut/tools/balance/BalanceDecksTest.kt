package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.stats.CardSourceRow
import com.saturne.cut.domain.battle.stats.FormulaConfig
import com.saturne.cut.domain.battle.stats.StatShape
import com.saturne.cut.domain.model.CardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Outil d'équilibrage : decks de même courbe et même composition (CineClap/02-regles/draft.md, composition-decks.md). */
class BalanceDecksTest {
    /** Pool synthétique : 400 films et 200 personnes, autant de cartes dans chaque bande de coût, votes et notes variés. */
    private val pool: BalancePool by lazy {
        val rnd = Random(5)
        val bounds = FormulaConfig().bandBounds
        val rows = (0 until 600).map { i ->
            val person = i >= 400
            val cost = 1 + i % 5
            BalanceRow(
                CardSourceRow(
                    dbId = i + 1,
                    mediaType = if (person) CardSourceRow.MEDIA_PERSON else i % 2,
                    rarityId = 1,
                    notoriety = bounds[cost - 1] + rnd.nextDouble() * (bounds[cost] - bounds[cost - 1]) * 0.99,
                    voteAverage = if (person) 0.0 else 3 + rnd.nextDouble() * 6,
                    voteCount = if (person) 0.0 else rnd.nextDouble() * 20_000,
                ),
                releaseYear = 1950 + i % 70,
            )
        }
        BalancePool(rows, FormulaConfig())
    }

    @Test fun twoDecksFromSameTemplate_haveSameCostsAndComposition() {
        val filler = DeckFiller(pool)
        val src = TemplateSource("test", 5, naturalCurve = false)
        repeat(50) { k ->
            val rng = Random(k)
            val t = src.draw(pool, rng)
            val a = filler.fill(t, DeckStyle.ANY, rng).deck
            val b = filler.fill(t, DeckStyle.GLASS, rng).deck
            for (deck in listOf(a, b)) {
                assertEquals(12, deck.size)
                assertEquals(12, deck.map { it.id.substring(1) }.toSet().size)
                assertEquals(t.filmCosts, deck.filterIsInstance<FilmDef>().map { it.cost }.sorted())
                assertEquals(t.actorCosts, deck.filterIsInstance<PersonDef>().filter { it.kind == CardKind.ACTOR }.map { it.cost }.sorted())
                assertEquals(t.directorCosts, deck.filterIsInstance<PersonDef>().filter { it.kind == CardKind.DIRECTOR }.map { it.cost }.sorted())
            }
            assertTrue(t.persons == 4 || t.persons == 6)
        }
    }

    @Test fun tankStyle_picksOnlyTanks_whenAvailable() {
        val filler = DeckFiller(pool)
        val t = DeckTemplate(List(8) { 2 }, listOf(1, 2), listOf(1, 2))
        val filled = filler.fill(t, DeckStyle.TANK, Random(3))
        val shapes = filled.deck.filterIsInstance<FilmDef>().map { f -> pool.cards[pool.indexOf(f.id)].shape }
        assertEquals(0, filled.fallbacks)
        assertTrue(shapes.all { it == StatShape.TANK })
    }

    @Test fun allActorsAndAllDirectors_keepTheCurve() {
        val t = DeckTemplate(List(8) { 1 }, listOf(1, 3), listOf(2, 2))
        assertEquals(listOf(1, 3, 2, 2), t.allActors().actorCosts)
        assertEquals(listOf(1, 3, 2, 2), t.allDirectors().directorCosts)
        assertEquals(t.filmCosts, t.allDirectors().filmCosts)
    }
}
