package com.saturne.cut.ui.screens.deck

import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Cartes et decks inventés pour les aperçus Android Studio : aucune donnée de la base, les affiches sont des fonds de rareté. */
internal object DeckPreviewData {
    private fun film(id: Int, title: String, cost: Int, atk: Int, pv: Int, rarity: CardRarity) = DeckCardItem(
        DeckCard(id, isPerson = false, cost = cost, isMythic = rarity == CardRarity.MYTHIC),
        title, CardKind.MOVIE, rarity, posterPath = null, atk = atk, pv = pv,
    )

    private fun person(id: Int, title: String, cost: Int, bonus: Int, kind: CardKind, rarity: CardRarity) = DeckCardItem(
        DeckCard(id, isPerson = true, cost = cost, isMythic = false), title, kind, rarity, posterPath = null, bonus = bonus,
    )

    /** Les 8 films et séries d'un deck complet, aux coûts maximums de la structure. */
    val films = listOf(
        film(1, "Wire Room", 1, 4, 12, CardRarity.COMMON),
        film(2, "Maggie", 1, 8, 7, CardRarity.COMMON),
        film(3, "Les 39 Marches", 2, 8, 18, CardRarity.RARE),
        film(4, "Haute Tension", 2, 11, 13, CardRarity.RARE),
        film(5, "La Môme", 3, 14, 24, CardRarity.RARE),
        film(6, "Midway", 3, 17, 18, CardRarity.RARE),
        film(7, "Baby Driver", 4, 34, 22, CardRarity.EPIC),
        film(8, "Django Unchained", 5, 51, 25, CardRarity.LEGENDARY),
    )

    val persons = listOf(
        person(11, "Ang Lee", 2, 7, CardKind.DIRECTOR, CardRarity.RARE),
        person(12, "Joel Schumacher", 2, 6, CardKind.DIRECTOR, CardRarity.COMMON),
        person(13, "Halle Berry", 3, 5, CardKind.ACTOR, CardRarity.RARE),
        person(14, "Bruce Willis", 4, 10, CardKind.ACTOR, CardRarity.EPIC),
    )

    /** Des cartes possédées en plus, hors du deck. */
    val extraFilms = listOf(
        film(30, "Dune", 3, 20, 20, CardRarity.EPIC),
        film(31, "Alien", 2, 10, 15, CardRarity.RARE),
        film(32, "Seven", 4, 30, 28, CardRarity.EPIC),
        film(33, "Her", 1, 5, 11, CardRarity.COMMON),
        film(34, "Heat", 3, 18, 22, CardRarity.RARE),
        film(35, "Taxi Driver", 2, 12, 12, CardRarity.COMMON),
        film(36, "Le Parrain", 5, 55, 30, CardRarity.LEGENDARY),
        film(37, "Whiplash", 2, 9, 16, CardRarity.RARE),
    )

    val extraPersons = listOf(
        person(40, "Greta Gerwig", 2, 8, CardKind.DIRECTOR, CardRarity.RARE),
        person(41, "Tilda Swinton", 3, 7, CardKind.ACTOR, CardRarity.EPIC),
        person(42, "Jean Dujardin", 1, 3, CardKind.ACTOR, CardRarity.COMMON),
    )

    val mythic = film(20, "Psychose", 5, 30, 30, CardRarity.MYTHIC)

    val fullDeck = summarize(1, 1, isActive = true, films + persons)
    val partialDeck = summarize(2, 2, isActive = false, films.take(3) + persons.take(1))
    val emptyDeck = summarize(3, 3, isActive = false, emptyList())

    private val allOwned = films + persons + extraFilms + extraPersons
    private val locked = listOf(mythic, film(21, "Casino", 4, 23, 34, CardRarity.EPIC), film(22, "Memento", 3, 16, 20, CardRarity.RARE))

    /** Les cinq decks : le 1 complet, le 2 en cours, le 3 et le 4 vides, le 5 presque fini. [activeIndex] : celui qui est affiché. */
    fun fiveDecks(activeIndex: Int = 1): List<DeckSummary> = listOf(
        summarize(1, 1, activeIndex == 0, films + persons),
        summarize(2, 2, activeIndex == 1, films.take(3) + persons.take(1)),
        summarize(3, 3, activeIndex == 2, emptyList()),
        summarize(4, 4, activeIndex == 3, emptyList()),
        summarize(5, 5, activeIndex == 4, films.take(7) + persons),
    )

    /** La page Deck avec le deck [activeIndex] affiché et toute la collection d'exemple. */
    fun editorState(activeIndex: Int = 1): DeckUiState {
        val decks = fiveDecks(activeIndex)
        return DeckUiState(
            isLoading = false, decks = decks, selectedDeck = decks[activeIndex],
            owned = allOwned.sortedWith(DeckSort.COST.comparator(ascending = true)), ownedTotal = allOwned.size,
            locked = locked, lockedExhausted = true,
        )
    }

    val editorState: DeckUiState = editorState(1)
}
