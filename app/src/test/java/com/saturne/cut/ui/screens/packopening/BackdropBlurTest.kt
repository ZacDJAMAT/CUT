package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.ui.screens.packopening.components.animations.legendary.boxBlur
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BackdropBlurTest {

    private fun gray(value: Int) = (0xFF shl 24) or (value shl 16) or (value shl 8) or value

    @Test
    fun uniformImageIsUnchanged() {
        val pixels = IntArray(12) { gray(90) }
        boxBlur(pixels, width = 4, height = 3, radius = 2, passes = 3)
        assertArrayEquals(IntArray(12) { gray(90) }, pixels)
    }

    @Test
    fun brightPixelSpreadsToItsNeighbours() {
        val pixels = IntArray(9) { gray(if (it == 4) 90 else 0) }
        boxBlur(pixels, width = 3, height = 3, radius = 1, passes = 1)
        assertEquals(gray(10), pixels[4])
        assertEquals(gray(10), pixels[0])
    }
}
