package com.saturne.cut.ui.screens.gallery

import org.junit.Assert.assertEquals
import org.junit.Test

class CollectionProgressPercentTest {

    @Test
    fun `un total nul donne 0 pour cent`() {
        assertEquals(0, collectionProgressPercent(owned = 0, total = 0))
    }

    @Test
    fun `un total negatif donne 0 pour cent`() {
        assertEquals(0, collectionProgressPercent(owned = 5, total = -1))
    }

    @Test
    fun `aucune carte possedee donne 0 pour cent`() {
        assertEquals(0, collectionProgressPercent(owned = 0, total = 20440))
    }

    @Test
    fun `le pourcentage est arrondi vers le bas`() {
        // 1234 / 20440 = 6,04 %
        assertEquals(6, collectionProgressPercent(owned = 1234, total = 20440))
    }

    @Test
    fun `100 pour cent n'est atteint que si tout est possede`() {
        assertEquals(99, collectionProgressPercent(owned = 20439, total = 20440))
        assertEquals(100, collectionProgressPercent(owned = 20440, total = 20440))
    }

    @Test
    fun `plus de cartes possedees que le total reste borne a 100`() {
        assertEquals(100, collectionProgressPercent(owned = 30000, total = 20440))
    }

    @Test
    fun `un nombre possede negatif reste borne a 0`() {
        assertEquals(0, collectionProgressPercent(owned = -3, total = 20440))
    }

    @Test
    fun `des valeurs extremes ne debordent pas`() {
        assertEquals(100, collectionProgressPercent(owned = Int.MAX_VALUE, total = Int.MAX_VALUE))
    }
}
