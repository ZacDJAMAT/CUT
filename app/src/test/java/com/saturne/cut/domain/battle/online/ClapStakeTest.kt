package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.wallet.WalletRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Mise d'un match public (Clap!) : montants, Clap! possible, bonus du dernier tour, gain, plafond d'un joueur. */
class ClapStakeTest {
    private val open = MatchStake(capA = 200, capB = 200)
    private val lastTurn = ClapStakes.LAST_TURN

    @Test fun `sans Clap!, 50 chacun`() {
        assertEquals(50, open.stake)
        assertEquals(50, open.stakeAt(1))
        assertEquals(50, open.stakeAt(5))
    }

    @Test fun `un Clap! monte la mise de chacun tout de suite, sans acceptation`() {
        assertEquals(100, open.withClap(Seat.HOST, 2).stake)
        assertEquals(100, open.withClap(Seat.GUEST, 5).stake)
    }

    @Test fun `un Clap! de chaque joueur, 100 puis 150 chacun`() {
        val one = open.withClap(Seat.HOST, 1)
        val both = one.withClap(Seat.GUEST, 2)
        assertEquals(100, one.stake)
        assertEquals(150, both.stake)
    }

    @Test fun `le dernier tour ajoute 50 chacun, avec ou sans Clap!, 200 chacun au plus`() {
        assertEquals(100, open.stakeAt(lastTurn))
        assertEquals(150, open.withClap(Seat.HOST, 3).stakeAt(lastTurn))
        val both = open.withClap(Seat.HOST, 1).withClap(Seat.GUEST, 2)
        assertEquals(150, both.stakeAt(5))
        assertEquals(200, both.stakeAt(lastTurn))
        assertEquals(ClapStakes.MAX_STAKE, both.stakeAt(lastTurn))
    }

    @Test fun `le bonus du dernier tour reste dans le plafond de la partie`() {
        assertEquals(50, MatchStake(capA = 50, capB = 200).stakeAt(lastTurn))
        val capped = MatchStake(capA = 100, capB = 200).withClap(Seat.HOST, 1)
        assertEquals(100, capped.stakeAt(lastTurn))
        assertEquals(150, MatchStake(capA = 150, capB = 150).withClap(Seat.HOST, 1).stakeAt(lastTurn))
    }

    @Test fun `Clap! possible une fois, tours 1 à 5, avant mon coup, dans le plafond`() {
        assertTrue(open.canClap(Seat.HOST, 1, moveSent = false))
        assertTrue(open.canClap(Seat.HOST, 5, moveSent = false))
        assertFalse(open.canClap(Seat.HOST, 6, moveSent = false))
        assertFalse(open.canClap(Seat.HOST, 0, moveSent = false))
        assertFalse(open.canClap(Seat.HOST, 3, moveSent = true))
        assertFalse(open.withClap(Seat.HOST, 1).canClap(Seat.HOST, 2, moveSent = false))
        assertTrue(open.withClap(Seat.HOST, 1).canClap(Seat.GUEST, 1, moveSent = false))
        // Plafond 100 : un seul Clap! dans la partie ; plafond 50 : aucun ; plafond 150 : deux
        val poor = MatchStake(capA = 200, capB = 100)
        assertTrue(poor.canClap(Seat.HOST, 1, moveSent = false))
        assertFalse(poor.withClap(Seat.HOST, 1).canClap(Seat.GUEST, 1, moveSent = false))
        assertFalse(MatchStake(capA = 50, capB = 200).canClap(Seat.GUEST, 1, moveSent = false))
        val mid = MatchStake(capA = 150, capB = 150)
        assertTrue(mid.withClap(Seat.HOST, 1).canClap(Seat.GUEST, 2, moveSent = false))
    }

    @Test fun `gain, la mise de chacun, perdue par le perdant, rien sans vainqueur`() {
        val clapped = open.withClap(Seat.GUEST, 1)
        assertEquals(100, clapped.net(Seat.HOST, MatchEnd(EndReason.CLAIM, Seat.HOST), endTurn = 3))
        assertEquals(-100, clapped.net(Seat.GUEST, MatchEnd(EndReason.CLAIM, Seat.HOST), endTurn = 3))
        assertEquals(0, clapped.net(Seat.GUEST, MatchEnd(EndReason.SCORE, null), lastTurn))
        assertEquals(0, clapped.net(Seat.GUEST, MatchEnd(EndReason.DESYNC, null), 4))
        assertEquals(0, clapped.net(Seat.GUEST, null, null))
    }

    @Test fun `le bonus du dernier tour est dû quand la fin est au tour 6`() {
        val scored = MatchEnd(EndReason.SCORE, Seat.HOST)
        assertEquals(100, open.net(Seat.HOST, scored, lastTurn))
        assertEquals(-100, open.net(Seat.GUEST, scored, lastTurn))
        // Abandon avant le dernier tour : sans bonus ; endTurn absent (ancien match) : sans bonus
        val left = MatchEnd(EndReason.ABANDON, Seat.HOST)
        assertEquals(-50, open.net(Seat.GUEST, left, endTurn = 5))
        assertEquals(-50, open.net(Seat.GUEST, left, endTurn = null))
        assertEquals(-100, open.net(Seat.GUEST, left, endTurn = lastTurn))
        // Deux Clap! et dernier tour : 200 chacun, gain de 200
        val both = open.withClap(Seat.HOST, 1).withClap(Seat.GUEST, 2)
        assertEquals(200, both.net(Seat.HOST, scored, lastTurn))
        // Plafonné : le bonus ne dépasse pas ce que le plus pauvre pouvait payer
        assertEquals(-50, MatchStake(capA = 50, capB = 200).net(Seat.GUEST, scored, lastTurn))
    }

    @Test fun `plafond d'un joueur selon son solde`() {
        assertNull(ClapStakes.capFor(0))
        assertNull(ClapStakes.capFor(49))
        assertEquals(50, ClapStakes.capFor(50))
        assertEquals(50, ClapStakes.capFor(99))
        assertEquals(100, ClapStakes.capFor(100))
        assertEquals(100, ClapStakes.capFor(149))
        assertEquals(150, ClapStakes.capFor(150))
        assertEquals(150, ClapStakes.capFor(199))
        assertEquals(200, ClapStakes.capFor(200))
        assertEquals(200, ClapStakes.capFor(WalletRules.MAX_BALANCE))
    }
}
