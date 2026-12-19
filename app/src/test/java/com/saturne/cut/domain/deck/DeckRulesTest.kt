package com.saturne.cut.domain.deck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CineClap/02-regles/composition-decks.md : 12 cases à coût maximum, une copie, mythiques sans limite de nombre. */
class DeckRulesTest {
    private var nextId = 1
    private fun film(cost: Int, mythic: Boolean = false) = DeckCard(nextId++, isPerson = false, cost = cost, isMythic = mythic)
    private fun person(cost: Int) = DeckCard(nextId++, isPerson = true, cost = cost, isMythic = false)
    private fun exactDeck() = DeckStructure.FILM_MAX_COSTS.map { film(it) } + DeckStructure.PERSON_MAX_COSTS.map { person(it) }

    @Test fun theStructureHasEightFilmsAndFourPersons() {
        assertEquals(12, DeckStructure.SIZE)
        assertEquals(8, DeckStructure.slots.count { !it.isPerson })
        assertEquals(4, DeckStructure.slots.count { it.isPerson })
    }

    @Test fun aDeckAtTheMaximumCostsIsComplete() = assertTrue(DeckRules.layout(exactDeck()).isComplete)

    @Test fun cheaperCardsFitBiggerSlots() {
        val deck = List(8) { film(1) } + List(4) { person(1) }
        assertTrue(DeckRules.layout(deck).isComplete)
    }

    @Test fun theOrderOfAddingDoesNotMatter() {
        val deck = exactDeck()
        assertTrue(DeckRules.layout(deck.reversed()).isComplete)
        assertTrue(DeckRules.layout(deck.shuffled(kotlin.random.Random(3))).isComplete)
    }

    @Test fun twoPersonsOfCostFiveFitButNotAThird() {
        val deck = listOf(person(5), person(5))
        assertEquals(DeckAddError.NO_FREE_SLOT, DeckRules.addError(deck, person(4)))
        assertNull(DeckRules.addError(deck, person(3)))
    }

    @Test fun aThirdFilmOfCostFiveOrFourHasNoSlot() {
        val deck = listOf(film(4), film(5))
        assertEquals(DeckAddError.NO_FREE_SLOT, DeckRules.addError(deck, film(4)))
        assertNull(DeckRules.addError(deck, film(3)))
    }

    @Test fun costsAboveEverySlotAreRefused() {
        assertEquals(DeckAddError.COST_NOT_ALLOWED, DeckRules.addError(emptyList(), person(6)))
        assertEquals(DeckAddError.COST_NOT_ALLOWED, DeckRules.addError(emptyList(), film(6)))
    }

    @Test fun aMythicOfCostSixTakesTheFinaleSlot() {
        val mythic = film(6, mythic = true)
        assertNull(DeckRules.addError(emptyList(), mythic))
        assertEquals(DeckStructure.FILM_MAX_COSTS.lastIndex, DeckRules.layout(listOf(mythic)).slots.indexOf(mythic))
        assertEquals(DeckAddError.NO_FREE_SLOT, DeckRules.addError(listOf(mythic), film(5)))
    }

    @Test fun mythicsAreNotLimitedInNumber() {
        val deck = listOf(film(2, mythic = true), film(3, mythic = true), film(4, mythic = true))
        assertNull(DeckRules.addError(deck, film(1, mythic = true)))
        assertTrue(DeckRules.layout(deck + film(1, mythic = true)).unplaced.isEmpty())
    }

    @Test fun mythicsStillNeedASlotThatAcceptsTheirCost() {
        val finale = film(DeckStructure.FINALE_MYTHIC_COST, mythic = true)
        assertEquals(DeckAddError.NO_FREE_SLOT, DeckRules.addError(listOf(finale), film(DeckStructure.FINALE_MYTHIC_COST, mythic = true)))
    }

    @Test fun onlyOneCopyOfACard() {
        val card = film(1)
        assertEquals(DeckAddError.ALREADY_IN_DECK, DeckRules.addError(listOf(card), card))
        assertFalse(DeckRules.layout(listOf(card, card)).unplaced.isEmpty())
    }

    @Test fun filmsAndPersonsNeverShareSlots() {
        val films = List(8) { film(1) }
        assertEquals(DeckAddError.NO_FREE_SLOT, DeckRules.addError(films, film(1)))
        assertNull(DeckRules.addError(films, person(1)))
    }

    @Test fun anIncompleteDeckIsNotPlayable() = assertFalse(DeckRules.layout(exactDeck().drop(1)).isComplete)

    @Test fun averageCostIsTheMeanOfTheCards() {
        assertEquals(0.0, DeckRules.averageCost(emptyList()), 0.0)
        assertEquals(2.5, DeckRules.averageCost(listOf(film(1), film(2), film(3), film(4))), 1e-9)
    }

    @Test fun aFullDeckOnlyReplacesCardsWhoseSlotFitsTheNewOne() {
        val deck = exactDeck()
        val newFive = film(5)
        // Une seule case accepte un coût 5 : seule la carte qui l'occupe peut partir
        assertEquals(listOf(deck.first { !it.isPerson && it.cost == 5 }), DeckRules.replaceableBy(deck, newFive))
        // Un coût 1 entre partout chez les films : les 8 films peuvent partir, aucune personne
        assertEquals(deck.filter { !it.isPerson }.toSet(), DeckRules.replaceableBy(deck, film(1)).toSet())
    }

    @Test fun aSecondMythicCanReplaceTheFirstOne() {
        val first = film(2, mythic = true)
        val base = exactDeck()
        val deck = base - base.first { !it.isPerson && it.cost == 2 } + first
        assertTrue(first in DeckRules.replaceableBy(deck, film(2, mythic = true)))
    }

    @Test fun nothingReplacesACardAlreadyInTheDeck() {
        val deck = exactDeck()
        assertTrue(DeckRules.replaceableBy(deck, deck.first()).isEmpty())
    }

    @Test fun replaceSwapsTheCardAndRefusesWhatDoesNotFit() {
        val deck = exactDeck()
        val newFilm = film(1)
        val out = deck.first { !it.isPerson && it.cost == 5 }
        val swapped = DeckRules.replace(deck, out, newFilm)
        assertTrue(swapped != null && swapped.contains(newFilm) && !swapped.contains(out) && DeckRules.layout(swapped).isComplete)
        assertNull(DeckRules.replace(deck, deck.first { it.isPerson }, film(1)))
        assertNull(DeckRules.replace(deck, film(9), newFilm))
    }

    @Test fun costsFromFiveOnShareTheLastBucket() {
        assertEquals(5, DeckRules.costBucket(5))
        assertEquals(5, DeckRules.costBucket(6))
        assertEquals(3, DeckRules.costBucket(3))
    }
}
