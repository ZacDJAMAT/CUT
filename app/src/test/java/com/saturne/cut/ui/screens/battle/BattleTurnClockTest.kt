package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.online.OnlineProtocol
import org.junit.Assert.assertEquals
import org.junit.Test

/** Temps restant d'un tour recalé sur son démarrage réel (reprise de partie, écran recréé). */
class BattleTurnClockTest {
    private val start = 1_000_000L

    @Test fun debutInconnu_untourPlein() = assertEquals(TURN_LIMIT_MILLIS, remainingTurnMillis(null, start))

    @Test fun tourQuiVientDeCommencer_untourPlein() = assertEquals(TURN_LIMIT_MILLIS, remainingTurnMillis(start, start))

    @Test fun tourCommenceDepuisVingtSecondes_ilEnResteQuarante() =
        assertEquals(TURN_LIMIT_MILLIS - 20_000L, remainingTurnMillis(start, start + 20_000L))

    @Test fun tourDejaExpire_zero() {
        assertEquals(0L, remainingTurnMillis(start, start + TURN_LIMIT_MILLIS))
        assertEquals(0L, remainingTurnMillis(start, start + 10 * TURN_LIMIT_MILLIS))
    }

    @Test fun horlogeEnRetardSurLeDebut_neDepasseJamaisUnTourPlein() =
        assertEquals(TURN_LIMIT_MILLIS, remainingTurnMillis(start, start - 30_000L))

    @Test fun quitterEtRevenirEnBoucle_neRedonneJamaisDeTemps() {
        // Chaque retour recalcule depuis le même début : le temps restant ne fait que diminuer
        val remaining = (0L..70_000L step 10_000L).map { remainingTurnMillis(start, start + it) }
        assertEquals(remaining.sortedDescending(), remaining)
    }

    /** Le coup par défaut d'un adversaire absent se fonde sur la durée du tour : les deux constantes restent d'accord. */
    @Test fun dureeDuTour_estCelleDuProtocole() = assertEquals(TURN_LIMIT_MILLIS, OnlineProtocol.TURN_LIMIT_S * 1_000L)
}
