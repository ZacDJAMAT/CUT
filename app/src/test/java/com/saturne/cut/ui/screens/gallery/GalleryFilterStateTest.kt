package com.saturne.cut.ui.screens.gallery

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GalleryFilterStateTest {

    @Test
    fun `dans les miennes, chaque tri s'applique tel quel`() {
        SortOption.entries.forEach { option ->
            assertEquals(option, GalleryFilterState(sortOption = option, showAllCards = false).effectiveSort())
        }
    }

    @Test
    fun `dans toutes, un tri par date d'obtention retombe sur le tri par defaut`() {
        listOf(SortOption.ACQUIRED_RECENT, SortOption.ACQUIRED_OLDEST).forEach { option ->
            assertEquals(SortOption.DEFAULT, GalleryFilterState(sortOption = option, showAllCards = true).effectiveSort())
        }
    }

    @Test
    fun `dans toutes, les autres tris s'appliquent tels quels`() {
        SortOption.entries.filterNot { it.needsCollection }.forEach { option ->
            assertEquals(option, GalleryFilterState(sortOption = option, showAllCards = true).effectiveSort())
        }
    }

    @Test
    fun `le tri par defaut, ou son repli dans toutes, compte comme par defaut`() {
        assertTrue(GalleryFilterState().isSortDefault())
        assertTrue(GalleryFilterState(sortOption = SortOption.ACQUIRED_RECENT, showAllCards = true).isSortDefault())
        assertFalse(GalleryFilterState(sortOption = SortOption.ACQUIRED_RECENT, showAllCards = false).isSortDefault())
        assertFalse(GalleryFilterState(sortOption = SortOption.ALPHABETICAL).isSortDefault())
    }

    @Test
    fun `un tri par date choisi en Global est memorise puis applique en Ma collection`() {
        val global = GalleryFilterState(showAllCards = true).withSort(SortOption.ACQUIRED_RECENT)
        assertEquals(SortOption.ACQUIRED_RECENT, global.sortOption)
        assertEquals(SortOption.DEFAULT, global.effectiveSort())
        assertEquals(SortOption.ACQUIRED_RECENT, global.copy(showAllCards = false).effectiveSort())
    }

    @Test
    fun `choisir le tri par defaut revient a un tri par defaut`() {
        val filters = GalleryFilterState(sortOption = SortOption.ALPHABETICAL).withSort(SortOption.DEFAULT)
        assertTrue(filters.isSortDefault())
    }

    @Test
    fun `la recherche, un type ou une rarete reduisent les cartes montrees`() {
        assertTrue(GalleryFilterState().isNarrowed("batman"))
        assertTrue(GalleryFilterState(selectedKinds = setOf(CardKind.SERIES)).isNarrowed(""))
        assertTrue(GalleryFilterState(selectedRarities = setOf(CardRarity.RARE)).isNarrowed(""))
    }

    @Test
    fun `une recherche vide ou blanche et un tri seul ne reduisent rien`() {
        assertFalse(GalleryFilterState().isNarrowed(""))
        assertFalse(GalleryFilterState().isNarrowed("   "))
        assertFalse(GalleryFilterState(sortOption = SortOption.ALPHABETICAL).isNarrowed(""))
    }

    @Test
    fun `remettre a zero garde le mode d'affichage`() {
        val filters = GalleryFilterState(
            selectedKinds = setOf(CardKind.MOVIE),
            selectedRarities = setOf(CardRarity.EPIC),
            sortOption = SortOption.RELEASE_YEAR,
            showAllCards = true,
        )
        assertEquals(GalleryFilterState(showAllCards = true), filters.cleared())
    }

    @Test
    fun `basculer ajoute un element absent et retire un element present`() {
        assertEquals(setOf(CardKind.MOVIE), emptySet<CardKind>().toggled(CardKind.MOVIE))
        assertEquals(emptySet<CardKind>(), setOf(CardKind.MOVIE).toggled(CardKind.MOVIE))
    }

    @Test
    fun `les tris par date ne sont proposes que pour les miennes`() {
        assertEquals(SortOption.entries, availableSorts(showAllCards = false))
        assertFalse(availableSorts(showAllCards = true).any { it.needsCollection })
    }
}
