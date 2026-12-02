package com.saturne.cut.domain.collection

import org.junit.Assert.assertEquals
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

    private fun ids(cards: List<OwnedCard>) = cards.map { it.id }

    @Test
    fun `sans vitrine enregistree on montre les 5 meilleures`() {
        assertEquals(listOf("m1", "l2", "l1", "e1", "e2"), ids(ShowcasePicker.resolve(null, owned)))
    }

    @Test
    fun `l'ordre est stable a rarete et notoriete egales`() {
        assertEquals(ids(ShowcasePicker.resolve(null, owned)), ids(ShowcasePicker.resolve(null, owned.reversed())))
    }

    @Test
    fun `la vitrine enregistree garde son ordre, sans doublon ni carte non possedee`() {
        val saved = listOf("r1", "inconnue", "c1", "r1", "e2")
        assertEquals(listOf("r1", "c1", "e2"), ids(ShowcasePicker.resolve(saved, owned)))
    }

    @Test
    fun `la vitrine enregistree est limitee a 5 cartes`() {
        val saved = listOf("c1", "r1", "e1", "e2", "l1", "l2", "m1")
        assertEquals(ShowcasePicker.SHOWCASE_SIZE, ShowcasePicker.resolve(saved, owned).size)
    }

    @Test
    fun `une vitrine sans carte encore possedee retombe sur l'automatique`() {
        assertEquals(ids(ShowcasePicker.resolve(null, owned)), ids(ShowcasePicker.resolve(listOf("x"), owned)))
        assertEquals(ids(ShowcasePicker.resolve(null, owned)), ids(ShowcasePicker.resolve(emptyList(), owned)))
    }

    @Test
    fun `moins de 5 cartes possedees donnent une vitrine plus courte`() {
        assertEquals(listOf("c1"), ids(ShowcasePicker.resolve(null, owned.take(1))))
        assertEquals(emptyList<String>(), ids(ShowcasePicker.resolve(null, emptyList())))
    }
}
