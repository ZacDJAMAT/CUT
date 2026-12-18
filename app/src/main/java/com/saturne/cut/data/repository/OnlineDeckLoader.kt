package com.saturne.cut.data.repository

import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.battleId
import com.saturne.cut.data.local.toVisual
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.deck.DeckStructure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Decks d'un match en ligne, reconstruits à partir des ids publiés dans le match, avec le même assemblage que le deck du
 * joueur ([assembleBattleDeck]). Chaque appareil reconstruit ainsi les deux decks, le sien compris : la partie part des
 * mêmes définitions des deux côtés. Les ids viennent du réseau : tout ce qui n'est pas un deck complet du catalogue est refusé.
 */
class OnlineDeckLoader(
    private val cards: suspend (Collection<Int>) -> Map<Int, CardEntity>,
    private val castingLinks: suspend (List<Int>) -> Map<Int, List<Int>>,
) {
    constructor(repository: DeckRepository) : this(repository::cards, repository::castingLinks)

    /** Deck prêt à jouer ; null si [cardIds] n'est pas un deck valide (ids illisibles ou en double, carte absente, structure). */
    suspend fun load(cardIds: List<String>, deckId: String, name: String): NamedDeck? = withContext(Dispatchers.IO) {
        val ids = parseDeckIds(cardIds) ?: return@withContext null
        val byId = cards(ids)
        if (ids.any { it !in byId }) return@withContext null
        val deck = assembleBattleDeck(ids, byId, castingLinks(ids), deckId, name) ?: return@withContext null
        // Affiches de l'écran de partie, enregistrées comme pour le deck du joueur
        CardVisuals.register(ids.mapNotNull(byId::get).associate { battleId(it.id) to it.toVisual() })
        deck
    }
}

/**
 * Ids de cartes d'un deck publié, ou null s'ils ne peuvent pas former un deck : pas exactement [DeckStructure.SIZE] ids,
 * un id qui n'est pas un entier positif écrit simplement, ou un doublon (une copie de chaque carte).
 */
internal fun parseDeckIds(cardIds: List<String>): List<Int>? {
    if (cardIds.size != DeckStructure.SIZE) return null
    val ids = cardIds.map { text -> text.toIntOrNull()?.takeIf { it > 0 && it.toString() == text } ?: return null }
    return ids.takeIf { it.toSet().size == it.size }
}
