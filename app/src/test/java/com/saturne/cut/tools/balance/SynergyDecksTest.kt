package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.stats.CardSourceRow
import com.saturne.cut.domain.battle.stats.FormulaConfig
import com.saturne.cut.domain.model.CardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Outil d'équilibrage : decks avec synergies et jumeaux sans synergie (CineClap/02-regles/regles-combat.md section 5). */
class SynergyDecksTest {
    /** 400 films (id 1 à 400, sagas de 3 films pour les 90 premiers) et 200 personnes (id 401 à 600, chacune liée à 2 films sans saga). */
    private val pool: BalancePool by lazy {
        val rnd = Random(9)
        val bounds = FormulaConfig().bandBounds
        val rows = (0 until 600).map { i ->
            val person = i >= 400
            val cost = 1 + i % 5
            BalanceRow(
                CardSourceRow(
                    dbId = i + 1,
                    mediaType = if (person) CardSourceRow.MEDIA_PERSON else 0,
                    rarityId = 1,
                    notoriety = bounds[cost - 1] + rnd.nextDouble() * (bounds[cost] - bounds[cost - 1]) * 0.99,
                    voteAverage = if (person) 0.0 else 3 + rnd.nextDouble() * 6,
                    voteCount = if (person) 0.0 else rnd.nextDouble() * 20_000,
                ),
                releaseYear = 1990,
            )
        }
        val sagas = (1..90).associateWith { (it - 1) / 3 + 1 }
        val links = (401..600).associateWith { person -> setOf(100 + (person - 401) % 300 + 1, 100 + (person - 401 + 7) % 300 + 1).filter { it > 90 }.toSet() }
        BalancePool(rows, FormulaConfig(), SynergyData(sagas, links))
    }

    private val template = DeckTemplate(listOf(1, 1, 2, 2, 3, 3, 4, 4), listOf(3, 3), listOf(2, 2))

    private fun films(deck: List<CardDef>) = deck.filterIsInstance<FilmDef>()
    private fun sagaCounts(deck: List<CardDef>) = films(deck).mapNotNull { it.sagaId }.groupingBy { it }.eachCount()
    private fun linkedFilms(deck: List<CardDef>): Int {
        val films = films(deck)
        return deck.filterIsInstance<PersonDef>().sumOf { p -> films.count { it.id in p.castingLinks } }
    }

    @Test fun poolCarriesSagaAndCastingLinks() {
        assertEquals(1, pool.cards[0].film!!.sagaId)
        assertEquals(null, pool.cards[200].film!!.sagaId)
        assertTrue(pool.cards[450].actor!!.castingLinks.isNotEmpty())
        assertEquals(pool.cards[450].actor!!.castingLinks, pool.cards[450].director!!.castingLinks)
    }

    @Test fun sagaPairAndTrioMakeTheSynergyDeckOnly() {
        val decks = SynergyDecks(pool)
        for ((sizes, expected) in listOf(listOf(2) to listOf(2), listOf(3) to listOf(3), listOf(2, 2) to listOf(2, 2))) {
            repeat(30) { k ->
                val pair = decks.build(template, Random(k), sagaSizes = sizes)
                assertEquals(expected, sagaCounts(pair.synergy).values.sorted())
                assertTrue("le jumeau n'a aucune saga", sagaCounts(pair.baseline).isEmpty())
                for (deck in listOf(pair.synergy, pair.baseline)) {
                    assertEquals(12, deck.size)
                    assertEquals(12, deck.map { it.id.substring(1) }.toSet().size)
                    assertEquals(4, deck.count { it is PersonDef })
                }
                assertEquals(
                    "même courbe de coûts", pair.synergy.map { it.cost }.sorted(), pair.baseline.map { it.cost }.sorted(),
                )
            }
        }
    }

    @Test fun minSagaCostKeepsOnlyExpensiveMembers() {
        val decks = SynergyDecks(pool)
        repeat(20) { k ->
            val pair = decks.build(template, Random(k), sagaSizes = listOf(2), minSagaCost = 4)
            val members = films(pair.synergy).filter { it.sagaId != null }
            assertEquals(2, members.size)
            assertTrue(members.all { it.cost >= 4 })
        }
    }

    @Test fun castingLinksAreActiveInTheSynergyDeckWithTheSameCurve() {
        val decks = SynergyDecks(pool)
        for (links in 1..4) repeat(30) { k ->
            val pair = decks.build(template, Random(k), links = links)
            assertTrue("au moins $links liens actifs", linkedFilms(pair.synergy) >= links)
            assertTrue(sagaCounts(pair.synergy).isEmpty() && sagaCounts(pair.baseline).isEmpty())
            assertEquals(12, pair.synergy.size)
            assertEquals(pair.synergy.map { it.cost }.sorted(), pair.baseline.map { it.cost }.sorted())
            assertEquals(2, pair.synergy.count { it is PersonDef && it.kind == CardKind.ACTOR })
        }
    }

    @Test fun buildIsDeterministicForAGivenSeed() {
        val decks = SynergyDecks(pool)
        val a = decks.build(template, Random(4), sagaSizes = listOf(3), links = 2)
        val b = decks.build(template, Random(4), sagaSizes = listOf(3), links = 2)
        assertEquals(a.synergy.map { it.id }, b.synergy.map { it.id })
        assertEquals(a.baseline.map { it.id }, b.baseline.map { it.id })
    }
}
