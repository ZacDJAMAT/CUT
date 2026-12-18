package com.saturne.cut.ui.screens.packopening

import org.junit.Assert.assertEquals
import org.junit.Test

class PackRefillFormatTest {
    private val now = 1_000_000L
    private val minuteMs = 60_000L

    @Test fun `minutes pleines affichees telles quelles`() {
        assertEquals(7, minutesLeft(now + 7 * minuteMs, now))
        assertEquals(10, minutesLeft(now + 10 * minuteMs, now))
    }

    @Test fun `minute entamee arrondie au dessus`() {
        assertEquals(7, minutesLeft(now + 6 * minuteMs + 1, now))
        assertEquals(6, minutesLeft(now + 6 * minuteMs, now))
    }

    @Test fun `jamais 0 min tant qu'il reste du temps`() {
        assertEquals(1, minutesLeft(now + 1, now))
        assertEquals(1, minutesLeft(now + 59_999, now))
    }

    @Test fun `echeance passee reste a 1 min, jamais negatif`() {
        assertEquals(1, minutesLeft(now, now))
        assertEquals(1, minutesLeft(now - 5 * minuteMs, now))
    }
}
