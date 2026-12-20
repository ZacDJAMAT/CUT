package com.saturne.cut.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownFormatTest {
    private val second = 1_000L
    private val minute = 60 * second

    @Test fun `minutes et secondes, secondes sur deux chiffres`() {
        assertEquals("13:54", formatCountdown(13 * minute + 54 * second))
        assertEquals("0:01", formatCountdown(second))
        assertEquals("50:00", formatCountdown(50 * minute))
        assertEquals("1:05", formatCountdown(minute + 5 * second))
    }

    @Test fun `seconde entamee arrondie au dessus`() {
        assertEquals("13:54", formatCountdown(13 * minute + 53 * second + 1))
        assertEquals("10:00", formatCountdown(9 * minute + 59 * second + 999))
    }

    @Test fun `jamais 0 00 tant qu'il reste du temps`() {
        assertEquals("0:01", formatCountdown(1))
        assertEquals("0:01", formatCountdown(999))
    }

    @Test fun `delai ecoule ou negatif`() {
        assertEquals("0:00", formatCountdown(0))
        assertEquals("0:00", formatCountdown(-5 * minute))
    }
}
