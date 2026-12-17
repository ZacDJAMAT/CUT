package com.saturne.cut.data.repository

import com.saturne.cut.data.local.CardEntity
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.toBattleDef
import com.saturne.cut.data.local.toDeckCard
import com.saturne.cut.domain.battle.catalog.CardVisuals
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.deck.DeckRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.random.Random

/**
 * Les deux appareils d'un match reconstruisent les decks avec [assembleBattleDeck] : même résultat que l'ancienne
 * construction de `DeckRepository.toBattleDeck` (copiée ici comme référence), et refus de tout ce qui n'est pas un deck.
 */
class OnlineDeckLoaderTest {
    private fun entity(id: Int, mediaType: Int, cost: Int, rarityId: Int = 2, withStats: Boolean = true) = CardEntity(
        id = id, tmdbId = id * 10, mediaType = mediaType, title = "Carte $id", releaseYear = 2000 + id % 20, imagePath = "/$id.jpg",
        rarityId = rarityId, notorietyScore = 50.0, voteAverage = null, voteCount = null, mythicTitle = null, mythicDescription = null,
        cost = if (withStats) cost else null,
        atk = if (mediaType == MediaTypeCode.PERSON) null else cost + 2, pv = if (mediaType == MediaTypeCode.PERSON) null else cost * 3,
        actorBonus = if (mediaType == MediaTypeCode.PERSON) 4 else null, directorBonus = if (mediaType == MediaTypeCode.PERSON) 5 else null,
        statsVersion = 1, sagaId = if (id % 3 == 0) 7 else null,
    )

    /** Un deck complet : 8 films ou séries aux coûts des cases, 4 personnes ; ids volontairement dans le désordre. */
    private val films = listOf(31 to 1, 12 to 1, 45 to 2, 8 to 2, 27 to 3, 3 to 3, 50 to 4, 19 to 5)
        .mapIndexed { i, (id, cost) -> entity(id, if (i % 2 == 0) MediaTypeCode.MOVIE else MediaTypeCode.TV, cost) }
    private val persons = listOf(40 to 3, 6 to 3, 22 to 5, 15 to 5).map { (id, cost) -> entity(id, MediaTypeCode.PERSON, cost) }
    private val deck = films + persons
    private val byId = deck.associateBy { it.id }
    private val links = mapOf(40 to listOf(31, 8), 22 to listOf(50), 6 to emptyList())

    /** Construction de `toBattleDeck` avant l'extraction, telle quelle : l'oracle de l'équivalence. */
    private fun reference(ids: List<Int>, byId: Map<Int, CardEntity>, links: Map<Int, List<Int>>): List<CardDef>? {
        val entities = ids.mapNotNull { byId[it] }
        if (entities.size != ids.size || !DeckRules.layout(entities.mapNotNull { it.toDeckCard() }).isComplete) return null
        return entities
            .sortedWith(compareBy({ it.mediaType == MediaTypeCode.PERSON }, { it.cost }, { it.id }))
            .map { it.toBattleDef(castingWorkIds = links[it.id].orEmpty()) ?: return null }
    }

    @Test fun assembly_matchesTheFormerConstruction_whateverTheIdOrder() {
        val random = Random(42)
        repeat(50) {
            val ids = deck.map { it.id }.shuffled(random)
            val built = assembleBattleDeck(ids, byId, links, "online-A", "Hôte")
            assertEquals(reference(ids, byId, links), built?.cards)
            assertEquals(NamedDeck("online-A", "Hôte", tier = 0, cards = requireNotNull(built).cards), built)
        }
    }

    @Test fun assembly_sortsFilmsThenPersons_byCostThenId() {
        val built = assembleBattleDeck(deck.map { it.id }.shuffled(Random(7)), byId, links, "d", "n")
        assertEquals(
            listOf("c12", "c31", "c8", "c45", "c3", "c27", "c50", "c19", "c6", "c40", "c15", "c22"),
            built?.cards?.map { it.id },
        )
    }

    @Test fun assembly_rejectsMissingCards_incompleteDecks_andCardsWithoutStats() {
        val ids = deck.map { it.id }
        assertNull(assembleBattleDeck(ids, byId - 50, links, "d", "n"))
        assertNull(assembleBattleDeck(ids.drop(1), byId, links, "d", "n"))
        // Un film de coût 5 dans une case de coût 1 : hors structure
        assertNull(assembleBattleDeck(ids, byId + (31 to entity(31, MediaTypeCode.MOVIE, 5)), links, "d", "n"))
        assertNull(assembleBattleDeck(ids, byId + (6 to entity(6, MediaTypeCode.PERSON, 3, withStats = false)), links, "d", "n"))
        for (broken in listOf(byId - 50, byId + (31 to entity(31, MediaTypeCode.MOVIE, 5)))) {
            assertNull(reference(ids, broken, links))
        }
    }

    @Test fun parseDeckIds_acceptsOnlyTwelveDistinctPlainPositiveIds() {
        val ids = deck.map { it.id.toString() }
        assertEquals(deck.map { it.id }, parseDeckIds(ids))
        assertNull(parseDeckIds(ids.drop(1)))
        assertNull(parseDeckIds(ids + "99"))
        for (bad in listOf("x", "007", "-3", "0", "+5", " 5", "1e3", "99999999999")) {
            assertNull(bad, parseDeckIds(ids.dropLast(1) + bad))
        }
        assertNull(parseDeckIds(ids.dropLast(1) + ids.first()))
    }

    @Test fun load_buildsTheSameDeck_andRegistersThePosters() = runBlocking {
        val loader = OnlineDeckLoader(cards = { ask -> byId.filterKeys { it in ask } }, castingLinks = { links })
        val loaded = loader.load(deck.map { it.id.toString() }.shuffled(Random(3)), "online-B", "Invité")
        assertEquals(assembleBattleDeck(deck.map { it.id }, byId, links, "online-B", "Invité"), loaded)
        assertNotNull(CardVisuals.find("c22"))
    }

    @Test fun load_refusesMalformedIds_withoutReadingTheCatalog() = runBlocking {
        var reads = 0
        val loader = OnlineDeckLoader(cards = { reads++; byId }, castingLinks = { links })
        assertNull(loader.load(listOf("1", "2"), "d", "n"))
        assertNull(loader.load(deck.map { it.id.toString() }.dropLast(1) + "abc", "d", "n"))
        assertEquals(0, reads)
        // Ids bien formés mais absents du catalogue de cet appareil
        assertNull(OnlineDeckLoader(cards = { byId - 50 }, castingLinks = { links }).load(deck.map { it.id.toString() }, "d", "n"))
    }
}
