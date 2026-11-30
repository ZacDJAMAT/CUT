package com.saturne.cut.domain.collection

import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CollectionProgressTest {

    private val catalog = listOf(
        CardGroupCount(rarityId = 1, mediaType = 0, count = 10), // communes, films
        CardGroupCount(rarityId = 1, mediaType = 2, count = 6),  // communes, personnes
        CardGroupCount(rarityId = 5, mediaType = 1, count = 2),  // mythiques, séries
    )

    @Test
    fun `sans carte possedee la progression est nulle`() {
        val progress = CollectionProgress.of(owned = emptyList(), catalog = catalog)

        assertEquals(Tally(owned = 0, total = 18), progress.overall)
        assertEquals(0f, progress.overall.fraction, 0f)
    }

    @Test
    fun `le total se repartit par rarete et par categorie`() {
        val owned = listOf(
            CardGroupCount(rarityId = 1, mediaType = 0, count = 4),
            CardGroupCount(rarityId = 5, mediaType = 1, count = 2),
        )

        val progress = CollectionProgress.of(owned, catalog)

        assertEquals(Tally(6, 18), progress.overall)
        assertEquals(Tally(4, 16), progress.byRarity.getValue(CardRarity.COMMON))
        assertEquals(Tally(0, 0), progress.byRarity.getValue(CardRarity.RARE))
        assertEquals(Tally(2, 2), progress.byRarity.getValue(CardRarity.MYTHIC))
        assertEquals(Tally(4, 10), progress.byCategory.getValue(CollectionCategory.MOVIE))
        assertEquals(Tally(2, 2), progress.byCategory.getValue(CollectionCategory.SERIES))
        assertEquals(Tally(0, 6), progress.byCategory.getValue(CollectionCategory.PERSON))
    }

    @Test
    fun `une rarete complete est detectee et une rarete vide ne l'est pas`() {
        val owned = listOf(CardGroupCount(rarityId = 5, mediaType = 1, count = 2))

        val progress = CollectionProgress.of(owned, catalog)

        assertTrue(progress.byRarity.getValue(CardRarity.MYTHIC).complete)
        assertFalse(progress.byRarity.getValue(CardRarity.RARE).complete)
        assertEquals(0f, progress.byRarity.getValue(CardRarity.RARE).fraction, 0f)
    }

    @Test
    fun `le possede est borne au catalogue`() {
        val owned = listOf(CardGroupCount(rarityId = 1, mediaType = 0, count = 50))

        val progress = CollectionProgress.of(owned, catalog)

        assertEquals(Tally(10, 18), progress.overall)
        assertEquals(1f, progress.byCategory.getValue(CollectionCategory.MOVIE).fraction, 0f)
    }

    @Test
    fun `plusieurs lignes d'une meme cellule sont additionnees`() {
        val owned = listOf(
            CardGroupCount(rarityId = 1, mediaType = 0, count = 2),
            CardGroupCount(rarityId = 1, mediaType = 0, count = 3),
        )

        assertEquals(Tally(5, 18), CollectionProgress.of(owned, catalog).overall)
    }
}
