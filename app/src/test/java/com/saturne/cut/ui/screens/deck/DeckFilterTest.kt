package com.saturne.cut.ui.screens.deck

import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Le filtre de la collection : coût exact à choix multiple, type, recherche et tri. */
class DeckFilterTest {
    private var nextId = 1
    private fun film(title: String, cost: Int, atk: Int = 10, pv: Int = 10, rarity: CardRarity = CardRarity.COMMON) = DeckCardItem(
        DeckCard(nextId++, isPerson = false, cost = cost, isMythic = rarity == CardRarity.MYTHIC), title, CardKind.MOVIE, rarity, null, atk = atk, pv = pv,
    )

    private fun person(title: String, cost: Int, kind: CardKind, bonus: Int) = DeckCardItem(
        DeckCard(nextId++, isPerson = true, cost = cost, isMythic = false), title, kind, CardRarity.COMMON, null, bonus = bonus,
    )

    private val cards = listOf(film("Alien", 2), film("Brazil", 3), film("Casino", 5), film("Dune", 6, rarity = CardRarity.MYTHIC), person("Ed Wood", 3, CardKind.DIRECTOR, 6))

    @Test fun noCostMeansEveryCost() = assertEquals(5, cards.count { DeckFilter().matches(it) })

    @Test fun aCostShowsOnlyThatExactCost() {
        val shown = cards.filter { DeckFilter(costs = setOf(3)).matches(it) }.map { it.title }
        // Pas de coûts inférieurs : le coût 3, pas « jusqu'à 3 »
        assertEquals(listOf("Brazil", "Ed Wood"), shown)
    }

    @Test fun severalCostsAreAllShown() {
        assertEquals(listOf("Alien", "Brazil", "Ed Wood"), cards.filter { DeckFilter(costs = setOf(2, 3)).matches(it) }.map { it.title })
    }

    @Test fun theLastCostChipGathersFiveAndMore() {
        assertEquals(listOf("Casino", "Dune"), cards.filter { DeckFilter(costs = setOf(5)).matches(it) }.map { it.title })
    }

    @Test fun costMaskHasOneBitPerChipAndZeroMeansAll() {
        assertEquals(0, DeckFilter().costMask())
        assertEquals((1 shl 2) or (1 shl 5), DeckFilter(costs = setOf(2, 5)).costMask())
        // Un coût de 6 est rangé dans le bit de « 5+ », comme dans la requête du catalogue
        assertEquals(1 shl 5, DeckFilter(costs = setOf(6)).costMask())
    }

    @Test fun typeAndQueryNarrowTheList() {
        assertEquals(listOf("Ed Wood"), cards.filter { DeckFilter(types = setOf(DeckTypeFilter.PERSONS)).matches(it) }.map { it.title })
        assertEquals(listOf("Dune"), cards.filter { DeckFilter(query = " dun ").matches(it) }.map { it.title })
        assertFalse(DeckFilter(query = "zzz").matches(cards.first()))
    }

    @Test fun sortingByCostThenRarityThenName() {
        val sorted = cards.sortedWith(DeckSort.COST.comparator(ascending = true)).map { it.title }
        assertEquals(listOf("Alien", "Brazil", "Ed Wood", "Casino", "Dune"), sorted)
    }

    @Test fun descendingRarityPutsTheRarestFirst() {
        assertEquals("Dune", cards.sortedWith(DeckSort.RARITY.comparator(ascending = false)).first().title)
    }

    @Test fun directionOnlyReversesTheChosenKey() {
        // Le coût 3 réunit Brazil et Ed Wood : à égalité, ils restent par titre dans les deux sens
        val sorted = cards.sortedWith(DeckSort.COST.comparator(ascending = false)).map { it.title }
        assertEquals(listOf("Dune", "Casino", "Brazil", "Ed Wood", "Alien"), sorted)
    }

    @Test fun seriesAreFilteredApartFromFilms() {
        val series = film("Fargo", 2).copy(kind = CardKind.SERIES)
        val all = cards + series
        assertEquals(listOf("Fargo"), all.filter { DeckFilter(types = setOf(DeckTypeFilter.SERIES)).matches(it) }.map { it.title })
        assertFalse(DeckFilter(types = setOf(DeckTypeFilter.FILMS)).matches(series))
        assertEquals(all.size - 1, all.count { DeckFilter(types = setOf(DeckTypeFilter.FILMS, DeckTypeFilter.SERIES)).matches(it) })
    }

    @Test fun theSortButtonLoopsThroughEveryCriterion() {
        assertEquals(DeckSort.RARITY, DeckSort.COST.next())
        assertEquals(DeckSort.COST, DeckSort.NAME.next())
    }

    @Test fun personsSortByTheirBonusInTheirStat() {
        val actor = person("Acteur", 3, CardKind.ACTOR, 9)
        val director = person("Réalisateur", 3, CardKind.DIRECTOR, 7)
        assertEquals(9, actor.attack)
        assertEquals(0, actor.health)
        assertEquals(7, director.health)
        assertEquals(listOf("Acteur", "Réalisateur"), listOf(director, actor).sortedWith(DeckSort.ATK.comparator(ascending = false)).map { it.title })
    }

    @Test fun onlyTheRestrictionsCountAsRestricting() {
        assertFalse(DeckFilter().isRestricting)
        assertFalse(DeckFilter(sort = DeckSort.NAME, ascending = false).isRestricting)
        assertTrue(DeckFilter(costs = setOf(1)).isRestricting)
        assertTrue(DeckFilter(query = "a").isRestricting)
    }
}
