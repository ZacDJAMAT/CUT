package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.wallet.WalletRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mise d'un match public (Clap!) : montants, Clap! possible, acceptation, gain, plafond d'un joueur. */
class ClapStakeTest {
    private val open = MatchStake(capA = 200, capB = 200)

    @Test fun `sans Clap!, 50 en jeu et 50 engagés de chaque côté`() {
        assertEquals(50, open.stake)
        assertNull(open.next)
        assertEquals(50, open.engaged(Seat.HOST))
        assertEquals(50, open.engaged(Seat.GUEST))
    }

    @Test fun `un Clap! en attente, le Clapeur engage 100, la mise reste à 50 jusqu'à l'acceptation`() {
        val clapped = open.withClap(Seat.HOST, 2)
        assertEquals(50, clapped.stake)
        assertEquals(100, clapped.next)
        assertEquals(100, clapped.engaged(Seat.HOST))
        assertEquals(50, clapped.engaged(Seat.GUEST))
        val accepted = clapped.copy(acceptedA = true)
        assertEquals(100, accepted.stake)
        assertNull(accepted.next)
        assertEquals(100, accepted.engaged(Seat.GUEST))
    }

    @Test fun `deux Clap! acceptés, 200 au plus`() {
        val both = open.copy(clapA = 1, clapB = 2, acceptedA = true, acceptedB = true)
        assertEquals(ClapStakes.MAX_STAKE, both.stake)
        assertEquals(200, both.engaged(Seat.HOST))
        // Clap! croisés en attente : chacun engage le double de la mise en jeu
        val crossed = open.copy(clapA = 1, clapB = 1)
        assertEquals(100, crossed.engaged(Seat.HOST))
        assertEquals(200, crossed.next)
    }

    @Test fun `Clap! possible une fois, tours 1 à 5, avant mon coup, dans le plafond`() {
        assertTrue(open.canClap(Seat.HOST, 1, moveSent = false))
        assertTrue(open.canClap(Seat.HOST, 5, moveSent = false))
        assertFalse(open.canClap(Seat.HOST, 6, moveSent = false))
        assertFalse(open.canClap(Seat.HOST, 0, moveSent = false))
        assertFalse(open.canClap(Seat.HOST, 3, moveSent = true))
        assertFalse(open.withClap(Seat.HOST, 1).canClap(Seat.HOST, 2, moveSent = false))
        assertTrue(open.withClap(Seat.HOST, 1).canClap(Seat.GUEST, 1, moveSent = false))
        // Plafond 100 : un seul Clap! dans la partie ; plafond 50 : aucun
        val poor = MatchStake(capA = 200, capB = 100)
        assertTrue(poor.canClap(Seat.HOST, 1, moveSent = false))
        assertFalse(poor.withClap(Seat.HOST, 1).canClap(Seat.GUEST, 1, moveSent = false))
        assertFalse(MatchStake(capA = 50, capB = 200).canClap(Seat.GUEST, 1, moveSent = false))
    }

    @Test fun `le coup qui suit le tour du Clap! adverse l'accepte, une seule fois`() {
        val clapped = open.withClap(Seat.HOST, 2)
        assertFalse(clapped.mustAccept(Seat.GUEST, 2))
        assertTrue(clapped.mustAccept(Seat.GUEST, 3))
        assertFalse(clapped.mustAccept(Seat.HOST, 3))
        assertFalse(clapped.copy(acceptedA = true).mustAccept(Seat.GUEST, 4))
        assertFalse(open.mustAccept(Seat.GUEST, 3))
    }

    @Test fun `gain, la mise en jeu, perdue par le perdant, rien sans vainqueur`() {
        val accepted = open.copy(clapB = 1, acceptedB = true)
        assertEquals(100, accepted.net(Seat.HOST, MatchEnd(EndReason.SCORE, Seat.HOST)))
        assertEquals(-100, accepted.net(Seat.GUEST, MatchEnd(EndReason.SCORE, Seat.HOST)))
        assertEquals(0, accepted.net(Seat.GUEST, MatchEnd(EndReason.SCORE, null)))
        assertEquals(0, accepted.net(Seat.GUEST, MatchEnd(EndReason.DESYNC, null)))
        assertEquals(0, accepted.net(Seat.GUEST, null))
        // Quitter pendant l'attente du Clap! adverse coûte l'ancienne mise
        assertEquals(-50, open.withClap(Seat.HOST, 3).net(Seat.GUEST, MatchEnd(EndReason.ABANDON, Seat.HOST)))
    }

    @Test fun `plafond d'un joueur selon son solde`() {
        assertNull(ClapStakes.capFor(0))
        assertNull(ClapStakes.capFor(49))
        assertEquals(50, ClapStakes.capFor(50))
        assertEquals(50, ClapStakes.capFor(99))
        assertEquals(100, ClapStakes.capFor(100))
        assertEquals(100, ClapStakes.capFor(199))
        assertEquals(200, ClapStakes.capFor(200))
        assertEquals(200, ClapStakes.capFor(WalletRules.MAX_BALANCE))
    }
}
