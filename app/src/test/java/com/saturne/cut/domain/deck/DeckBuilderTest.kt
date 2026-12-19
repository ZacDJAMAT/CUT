package com.saturne.cut.domain.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CineClap/02-regles/composition-decks.md : construction automatique d'un deck. */
class DeckBuilderTest {
    private var nextId = 1

    private fun film(cost: Int, stats: Int = cost * 10, mythic: Boolean = false, saga: Int? = null) =
        BuilderCard(DeckCard(nextId++, isPerson = false, cost = cost, isMythic = mythic), atk = stats / 2, pv = stats - stats / 2, sagaId = saga)

    private fun person(cost: Int, bonus: Int = cost * 3, director: Boolean = false, links: Set<Int> = emptySet()) =
        BuilderCard(DeckCard(nextId++, isPerson = true, cost = cost, isMythic = false), bonus = bonus, isDirector = director, linkedWorks = links)

    private fun exact() = DeckStructure.FILM_MAX_COSTS.map { film(it) } +
        DeckStructure.PERSON_MAX_COSTS.mapIndexed { i, cost -> person(cost, director = i % 2 == 0) }

    private fun ids(deck: List<BuilderCard>) = deck.map { it.id }.toSet()
    private fun assertValid(deck: List<BuilderCard>) = assertTrue(DeckRules.layout(deck.map { it.card }).isComplete)

    @Test fun anEmptyDeckIsBuiltFromTheWholeCollection() {
        val weak = exact()
        val strong = DeckStructure.FILM_MAX_COSTS.map { film(it, it * 10 + 5) } +
            DeckStructure.PERSON_MAX_COSTS.mapIndexed { i, cost -> person(cost, cost * 3 + 3, director = i % 2 == 0) }
        val deck = DeckBuilder.complete(emptyList(), weak + strong)!!
        assertValid(deck)
        assertEquals(ids(strong), ids(deck))
    }

    @Test fun theCardsAlreadyInTheDeckStay() {
        val weak = listOf(film(5, 1), person(3, 1))
        val deck = DeckBuilder.complete(weak, exact() + exact())!!
        assertValid(deck)
        assertTrue(ids(deck).containsAll(ids(weak)))
    }

    @Test fun aCastingLinkWinsOverASlightlyStrongerFilm() {
        val linked = film(5, 50)
        val stronger = film(5, 51)
        val actor = person(5, links = setOf(linked.id))
        val others = exact().filter { it.card.isPerson || it.card.cost < 5 }
        val deck = DeckBuilder.complete(listOf(actor), others + linked + stronger)!!
        assertTrue(linked.id in ids(deck))
        assertFalse(stronger.id in ids(deck))
    }

    @Test fun aSagaPartnerWinsOverASlightlyStrongerFilm() {
        val first = film(3, 30, saga = 7)
        val partner = film(3, 30, saga = 7)
        val stronger = film(3, 31)
        val deck = DeckBuilder.complete(listOf(first), exact().filter { it.card.isPerson || it.card.cost != 3 } + partner + stronger + film(3, 20))!!
        assertTrue(partner.id in ids(deck))
    }

    @Test fun severalMythicsCanShareADeckWhenTheirCostsFit() {
        val mythics = listOf(film(2, 90, mythic = true), film(3, 90, mythic = true), film(4, 90, mythic = true), film(5, 90, mythic = true))
        val deck = DeckBuilder.complete(emptyList(), exact() + mythics)!!
        assertValid(deck)
        assertTrue(deck.count { it.card.isMythic } >= 2)
    }

    @Test fun mythicsOfTheSameTopCostStillShareOneSlot() {
        val mythics = List(4) { film(5, 90, mythic = true) }
        val deck = DeckBuilder.complete(emptyList(), exact() + mythics)!!
        assertValid(deck)
        assertEquals(1, deck.count { it.card.isMythic })
    }

    @Test fun aFullDeckCannotBeCompleted() {
        val full = exact()
        assertFalse(DeckBuilder.canComplete(full.map { it.card }, (full + exact()).map { it.card }))
        assertNull(DeckBuilder.complete(full, full + exact()))
    }

    @Test fun aCollectionTooSmallCannotCompleteTheDeck() {
        val owned = exact().drop(1)
        assertFalse(DeckBuilder.canComplete(emptyList(), owned.map { it.card }))
        assertNull(DeckBuilder.complete(emptyList(), owned))
    }

    /** Beaucoup de cartes, mais trop chères pour les petites cases. */
    @Test fun expensiveCardsDoNotFillSmallSlots() {
        val owned = List(20) { film(5) } + List(8) { person(5) }
        assertFalse(DeckBuilder.canComplete(emptyList(), owned.map { it.card }))
    }

    @Test fun mythicsCanFillSeveralMissingSlots() {
        val owned = exact().filter { it.card.isPerson || it.card.cost > 1 } + film(1, mythic = true) + film(1, mythic = true)
        assertTrue(DeckBuilder.canComplete(emptyList(), owned.map { it.card }))
    }

    @Test fun aMythicCanFillTheMissingSlot() {
        val owned = exact().drop(1) + film(1, mythic = true)
        assertNotNull(DeckBuilder.complete(emptyList(), owned))
    }

    @Test fun theResultDoesNotDependOnTheOrderOfTheCollection() {
        val owned = exact() + exact() + exact()
        assertEquals(ids(DeckBuilder.complete(emptyList(), owned)!!), ids(DeckBuilder.complete(emptyList(), owned.reversed())!!))
    }
}
