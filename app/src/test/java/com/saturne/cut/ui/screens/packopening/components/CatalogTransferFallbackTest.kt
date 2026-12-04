package com.saturne.cut.ui.screens.packopening.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogTransferFallbackTest {

    private val width = 1000f
    private val height = 2000f
    private val tolerance = 0.01f

    @Test
    fun twoColumns_keepsPreviousPlacement() {
        // Placement historique en 2 colonnes : 27 % et 73 % de la largeur, rangées à 28 % puis +22 %
        val first = fallbackCardCenter(index = 0, columns = 2, width = width, height = height)
        val second = fallbackCardCenter(index = 1, columns = 2, width = width, height = height)
        val third = fallbackCardCenter(index = 2, columns = 2, width = width, height = height)

        assertEquals(270f, first.x, tolerance)
        assertEquals(730f, second.x, tolerance)
        assertEquals(270f, third.x, tolerance)
        assertEquals(560f, first.y, tolerance)
        assertEquals(560f, second.y, tolerance)
        assertEquals(1000f, third.y, tolerance)
    }

    @Test
    fun threeColumns_spreadsAcrossWidthAndWrapsAfterThirdCard() {
        val centers = (0..3).map { fallbackCardCenter(index = it, columns = 3, width = width, height = height) }

        // Marges de 4 % : colonnes centrées à 4 + 92 × (0,5 ; 1,5 ; 2,5) / 3 %
        assertEquals(193.33f, centers[0].x, tolerance)
        assertEquals(500f, centers[1].x, tolerance)
        assertEquals(806.67f, centers[2].x, tolerance)
        assertEquals(centers[0].x, centers[3].x, tolerance)
        assertEquals(560f, centers[2].y, tolerance)
        assertEquals(1000f, centers[3].y, tolerance)
    }

    @Test
    fun zeroColumns_fallsBackToSingleCenteredColumn() {
        val center = fallbackCardCenter(index = 1, columns = 0, width = width, height = height)

        assertEquals(500f, center.x, tolerance)
        assertEquals(1000f, center.y, tolerance)
    }
}
