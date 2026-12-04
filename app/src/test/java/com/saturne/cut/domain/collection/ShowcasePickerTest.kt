package com.saturne.cut.domain.collection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShowcasePickerTest {

    private fun card(id: String, rarityId: Int, score: Double) = OwnedCard(
        id = id, count = 1, localCount = 1, acquiredAt = 0L, mediaType = 0,
        rarityId = rarityId, notorietyScore = score, title = id, releaseYear = null, dirty = false,
    )

    private val owned = listOf(
        card("c1", rarityId = 1, score = 90.0),
        card("m1", rarityId = 5, score = 10.0),
        card("l1", rarityId = 4, score = 50.0),
        card("l2", rarityId = 4, score = 80.0),
        card("e1", rarityId = 3, score = 5.0),
        card("e2", rarityId = 3, score = 5.0),
        card("r1", rarityId = 2, score = 99.0),
    )

    private fun ids(cards: List<OwnedCard?>) = cards.map { it?.id }
    private val none = List<String?>(5) { null }

    @Test
    fun `la photo initiale prend les 5 meilleures d'une vitrine jamais configuree`() {
        assertEquals(listOf("m1", "l2", "l1", "e1", "e2"), ShowcasePicker.initialSnapshot(null, owned))
    }

    @Test
    fun `l'ordre de la photo est stable a rarete et notoriete egales`() {
        assertEquals(ShowcasePicker.initialSnapshot(null, owned), ShowcasePicker.initialSnapshot(null, owned.reversed()))
    }

    @Test
    fun `pas de photo pour une vitrine deja configuree, meme vide, ni sans carte`() {
        assertNull(ShowcasePicker.initialSnapshot(emptyList(), owned))
        assertNull(ShowcasePicker.initialSnapshot(listOf("c1"), owned))
        assertNull(ShowcasePicker.initialSnapshot(null, emptyList()))
    }

    @Test
    fun `moins de 5 cartes donnent une photo plus courte`() {
        assertEquals(listOf("c1"), ShowcasePicker.initialSnapshot(null, owned.take(1)))
    }

    @Test
    fun `la vitrine enregistree garde ses places, un doublon ou une carte non possedee laisse une place vide`() {
        val saved = listOf("r1", "inconnue", "c1", "r1", "e2")
        assertEquals(listOf("r1", null, "c1", null, "e2"), ids(ShowcasePicker.resolve(saved, owned)))
    }

    @Test
    fun `la vitrine enregistree est limitee a 5 cartes`() {
        val saved = listOf("c1", "r1", "e1", "e2", "l1", "l2", "m1")
        assertEquals(ShowcasePicker.SHOWCASE_SIZE, ShowcasePicker.resolve(saved, owned).size)
    }

    @Test
    fun `une carte plus possedee disparait sans etre remplacee`() {
        assertEquals(none, ids(ShowcasePicker.resolve(listOf("x"), owned)))
        assertEquals(listOf(null, "c1", null, null, null), ids(ShowcasePicker.resolve(listOf("vendue", "c1"), owned)))
    }

    @Test
    fun `une vitrine vide ou jamais configuree reste vide`() {
        assertEquals(none, ids(ShowcasePicker.resolve(emptyList(), owned)))
        assertEquals(none, ids(ShowcasePicker.resolve(null, owned)))
    }
}
