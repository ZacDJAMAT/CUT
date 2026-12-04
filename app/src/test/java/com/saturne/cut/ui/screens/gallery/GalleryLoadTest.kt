package com.saturne.cut.ui.screens.gallery

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryLoadTest {

    private val criteria = CatalogCriteria(query = "", filters = GalleryFilterState(showAllCards = true))
    private val mineCriteria = CatalogCriteria(query = "", filters = GalleryFilterState())
    private val searchedCriteria = CatalogCriteria(query = "nolan", filters = GalleryFilterState())

    @Test
    fun `le total compte donne l'etat de toutes les cartes`() = runBlocking {
        assertEquals(GalleryUiState.AllCards(criteria, totalCount = 53), loadCatalogTotal(criteria) { 53 })
    }

    @Test
    fun `un echec de lecture devient une erreur de donnees locales, sans le message de l'exception`() = runBlocking {
        val state = loadCatalogTotal(criteria) { throw IllegalStateException("/data/user/0/secret.db corrompue") }
        assertEquals(GalleryUiState.Error(GalleryLoadError.LOCAL_DATA), state)
    }

    @Test
    fun `une annulation est relancee, pas transformee en erreur`() {
        assertThrows(CancellationException::class.java) {
            runBlocking { loadCatalogTotal(criteria) { throw CancellationException("nouvelle saisie") } }
        }
    }

    @Test
    fun `chaque liste de la collection devient un succes portant les criteres qui l'ont produite`() = runBlocking {
        val cards = listOf(GalleryCard(card(), owned = true))
        // Les critères servent de clé à la grille : de nouveaux critères la remettent en haut, une mise à jour de la collection non
        assertEquals(listOf(GalleryUiState.Success(cards, searchedCriteria)), flowOf(cards).toGalleryStates(searchedCriteria).toList())
    }

    @Test
    fun `seule une recherche ou un filtre appliques rendent une liste vide « aucun resultat »`() {
        assertTrue(GalleryUiState.Success(emptyList(), searchedCriteria).narrowed)
        assertTrue(GalleryUiState.Success(emptyList(), CatalogCriteria("", GalleryFilterState(selectedRarities = setOf(CardRarity.RARE)))).narrowed)
        assertFalse(GalleryUiState.Success(emptyList(), mineCriteria).narrowed)
        assertFalse(GalleryUiState.Success(emptyList(), CatalogCriteria("   ", GalleryFilterState(sortOption = SortOption.ALPHABETICAL))).narrowed)
    }

    @Test
    fun `un echec du flux de la collection devient une erreur au lieu de faire planter l'app`() = runBlocking {
        val failing = flow<List<GalleryCard>> {
            emit(emptyList())
            throw IllegalStateException("base fermee")
        }
        assertEquals(
            listOf(GalleryUiState.Success(emptyList(), mineCriteria), GalleryUiState.Error(GalleryLoadError.LOCAL_DATA)),
            failing.toGalleryStates(mineCriteria).toList(),
        )
    }

    @Test
    fun `une erreur grave de la JVM n'est pas changee en erreur de chargement`() {
        val fatal = flow<List<GalleryCard>> { throw StackOverflowError() }
        assertThrows(StackOverflowError::class.java) { runBlocking { fatal.toGalleryStates(mineCriteria).toList() } }
        assertThrows(StackOverflowError::class.java) { runBlocking { fatal.toPageStates().toList() } }
    }

    @Test
    fun `chaque page lue devient une page chargee`() = runBlocking {
        val cards = listOf(GalleryCard(card(), owned = false))
        assertEquals(listOf(GalleryPage.Loaded(cards)), flowOf(cards).toPageStates().toList())
    }

    @Test
    fun `un echec de lecture d'une page devient une page en echec au lieu de faire planter l'app`() = runBlocking {
        val failing = flow<List<GalleryCard>> { throw IllegalStateException("/data/user/0/secret.db corrompue") }
        assertEquals(listOf(GalleryPage.Failed), failing.toPageStates().toList())
    }

    @Test
    fun `une annulation dans une page est relancee, pas transformee en echec`() {
        val cancelled = flow<List<GalleryCard>> { throw CancellationException("page quittee") }
        assertThrows(CancellationException::class.java) { runBlocking { cancelled.toPageStates().toList() } }
    }

    @Test
    fun `dans le meme mode, la grille en place reste pendant le rechargement`() {
        val mine = GalleryUiState.Success(listOf(GalleryCard(card(), owned = true)), mineCriteria)
        val all = GalleryUiState.AllCards(criteria, totalCount = 53)
        assertEquals(mine, mine.whileReloading(showAllCards = false))
        assertEquals(all, all.whileReloading(showAllCards = true))
    }

    @Test
    fun `un changement de mode, une erreur ou un premier chargement montrent le chargement`() {
        val mine = GalleryUiState.Success(emptyList(), mineCriteria)
        val all = GalleryUiState.AllCards(criteria, totalCount = 53)
        assertEquals(GalleryUiState.Loading, mine.whileReloading(showAllCards = true))
        assertEquals(GalleryUiState.Loading, all.whileReloading(showAllCards = false))
        assertEquals(GalleryUiState.Loading, GalleryUiState.Error(GalleryLoadError.LOCAL_DATA).whileReloading(showAllCards = false))
        assertEquals(GalleryUiState.Loading, GalleryUiState.Loading.whileReloading(showAllCards = true))
    }

    private fun card() = CutCardModel(id = "1", name = "Carte", kind = CardKind.MOVIE, rarity = CardRarity.COMMON)
}
