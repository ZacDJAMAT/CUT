package com.saturne.cut.domain.collection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShowcaseSelectionTest {

    private fun card(id: String, rarityId: Int) = OwnedCard(
        id = id, count = 1, localCount = 1, acquiredAt = 0L, mediaType = 0,
        rarityId = rarityId, notorietyScore = 0.0, title = id, releaseYear = null, dirty = false,
    )

    private val owned = (1..7).map { card("c$it", rarityId = it % 5 + 1) }

    @Test
    fun `un ajout se place en fin de selection`() {
        assertEquals(listOf("a", "b"), ShowcaseSelection.toggle(listOf("a"), "b"))
    }

    @Test
    fun `retirer une carte fait remonter les suivantes`() {
        assertEquals(listOf("a", "c"), ShowcaseSelection.toggle(listOf("a", "b", "c"), "b"))
    }

    @Test
    fun `une selection pleine ignore un ajout mais accepte un retrait`() {
        val full = listOf("a", "b", "c", "d", "e")
        assertTrue(ShowcaseSelection.isFull(full))
        assertEquals(full, ShowcaseSelection.toggle(full, "f"))
        assertEquals(listOf("a", "b", "d", "e"), ShowcaseSelection.toggle(full, "c"))
    }

    @Test
    fun `une selection de quatre cartes n'est pas pleine`() {
        assertFalse(ShowcaseSelection.isFull(listOf("a", "b", "c", "d")))
    }

    @Test
    fun `le rang commence a un et vaut null hors selection`() {
        val selection = listOf("a", "b")
        assertEquals(1, ShowcaseSelection.rankOf(selection, "a"))
        assertEquals(2, ShowcaseSelection.rankOf(selection, "b"))
        assertNull(ShowcaseSelection.rankOf(selection, "z"))
    }

    @Test
    fun `une selection vide s'enregistre comme vitrine automatique`() {
        assertNull(ShowcaseSelection.toSaved(emptyList()))
        assertEquals(listOf("a"), ShowcaseSelection.toSaved(listOf("a")))
    }

    @Test
    fun `la selection de depart est la vitrine affichee`() {
        assertEquals(ShowcasePicker.resolve(null, owned).map { it.id }, ShowcaseSelection.initial(null, owned))
        assertEquals(listOf("c2", "c6"), ShowcaseSelection.initial(listOf("c2", "absente", "c6"), owned))
    }
}
