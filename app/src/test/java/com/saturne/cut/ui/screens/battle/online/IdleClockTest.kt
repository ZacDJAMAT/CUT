package com.saturne.cut.ui.screens.battle.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IdleClockTest {
    @Test
    fun sansGesteDepuisLeDelai_l_alerteSeLeveALOuvertureDuChrono() {
        val clock = IdleClock(0)
        assertFalse(clock.clockOpened(1, IDLE_MILLIS - 1))
        assertNull(clock.alertAtMillis)
        assertTrue(clock.clockOpened(2, IDLE_MILLIS))
        assertEquals(IDLE_MILLIS, clock.alertAtMillis)
    }

    @Test
    fun unSeulJugementParTour_unEcranRecreeNeRelevePasL_alerte() {
        val clock = IdleClock(0)
        assertTrue(clock.clockOpened(1, IDLE_MILLIS))
        assertFalse(clock.clockOpened(1, IDLE_MILLIS + 20_000))
        assertEquals(IDLE_MILLIS, clock.alertAtMillis)
    }

    @Test
    fun unGesteRemetLeCompteurAZeroEtArreteL_alerte() {
        val clock = IdleClock(0)
        clock.clockOpened(1, IDLE_MILLIS)
        clock.gesture(IDLE_MILLIS + 5_000)
        assertNull(clock.alertAtMillis)
        assertFalse(clock.clockOpened(2, IDLE_MILLIS + 5_000 + IDLE_MILLIS - 1))
        assertTrue(clock.clockOpened(3, IDLE_MILLIS + 5_000 + IDLE_MILLIS))
    }

    @Test
    fun lAttenteDeLAdversaireNeCompteQuePourRien() {
        val clock = IdleClock(0)
        clock.waiting(10_000, on = true)
        // Toujours en attente : le temps écoulé depuis le début de l'attente n'est pas de l'inactivité
        assertFalse(clock.clockOpened(1, 10_000 + 3 * IDLE_MILLIS))
        clock.waiting(10_000 + 3 * IDLE_MILLIS, on = false)
        assertFalse(clock.clockOpened(2, 3 * IDLE_MILLIS + 10_000 + IDLE_MILLIS - 10_001))
        assertTrue(clock.clockOpened(3, 3 * IDLE_MILLIS + 10_000 + IDLE_MILLIS))
    }

    @Test
    fun attendreDeuxFois_ledoubleSignalNeChangeRien() {
        val clock = IdleClock(0)
        clock.waiting(1_000, on = true)
        clock.waiting(2_000, on = true)
        clock.waiting(5_000, on = false)
        clock.waiting(9_000, on = false)
        assertFalse(clock.clockOpened(1, 4_000 + IDLE_MILLIS - 1))
        assertTrue(clock.clockOpened(2, 4_000 + IDLE_MILLIS))
    }
}
