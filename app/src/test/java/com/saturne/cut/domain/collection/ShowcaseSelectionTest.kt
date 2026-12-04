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

    private val empty = List<String?>(5) { null }

    @Test
    fun `un ajout prend la premiere place vide`() {
        assertEquals(listOf("a", "b", null, null, null), ShowcaseSelection.toggle(listOf("a", null, null, null, null), "b"))
        assertEquals(listOf("a", "c", "b", null, null), ShowcaseSelection.toggle(listOf("a", null, "b", null, null), "c"))
    }

    @Test
    fun `retirer une carte vide sa place sans decaler les autres`() {
        assertEquals(listOf("a", null, "c", null, null), ShowcaseSelection.toggle(listOf("a", "b", "c", null, null), "b"))
    }

    @Test
    fun `une selection pleine ignore un ajout mais accepte un retrait`() {
        val full = listOf("a", "b", "c", "d", "e")
        assertTrue(ShowcaseSelection.isFull(full))
        assertEquals(full, ShowcaseSelection.toggle(full, "f"))
        assertEquals(listOf("a", "b", null, "d", "e"), ShowcaseSelection.toggle(full, "c"))
    }

    @Test
    fun `un echange remplace la carte de la place choisie`() {
        assertEquals(listOf("a", "b", "f", "d", "e"), ShowcaseSelection.replace(listOf("a", "b", "c", "d", "e"), 2, "f"))
    }

    @Test
    fun `une selection avec une place vide n'est pas pleine`() {
        assertFalse(ShowcaseSelection.isFull(listOf("a", "b", null, "d", "e")))
    }

    @Test
    fun `la place commence a un et vaut null hors selection`() {
        val selection = listOf("a", null, "b", null, null)
        assertEquals(1, ShowcaseSelection.rankOf(selection, "a"))
        assertEquals(3, ShowcaseSelection.rankOf(selection, "b"))
        assertNull(ShowcaseSelection.rankOf(selection, "z"))
    }

    @Test
    fun `la selection de depart est la vitrine affichee, places vides comprises`() {
        assertEquals(listOf("c2", null, "c6", null, null), ShowcaseSelection.initial(listOf("c2", "absente", "c6"), owned))
        assertEquals(empty, ShowcaseSelection.initial(emptyList(), owned))
        assertEquals(empty, ShowcaseSelection.initial(null, owned))
    }

    @Test
    fun `les places vides s'enregistrent en chaine vide`() {
        assertEquals(listOf("a", "", "c", "", ""), ShowcaseSelection.toSaved(listOf("a", null, "c", null, null)))
        assertEquals(listOf("c1", null, "c3", null, null), ShowcaseSelection.initial(listOf("c1", "", "c3"), owned))
    }
}
