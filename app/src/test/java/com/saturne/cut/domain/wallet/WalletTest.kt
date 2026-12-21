package com.saturne.cut.domain.wallet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalletTest {

    @Test fun unSoldeSaisi_doitEtreUnEntierDansLesBornes() {
        assertEquals(0, WalletRules.parseBalance("0"))
        assertEquals(1_250, WalletRules.parseBalance(" 1250 "))
        assertEquals(WalletRules.MAX_BALANCE, WalletRules.parseBalance("999999"))
        listOf("", "abc", "-1", "1000000", "12,5", "99999999999").forEach { assertEquals(it, null, WalletRules.parseBalance(it)) }
    }

    @Test fun leSoldeSeLitParMonnaie() {
        val wallet = Wallet(billets = 12, statuettes = 3)
        assertEquals(12, wallet[Currency.BILLET])
        assertEquals(3, wallet[Currency.STATUETTE])
    }

    @Test fun un_solde_ne_descend_pas_sous_zero() {
        assertEquals(Wallet(0, 3), Wallet(5, 3).with(Currency.BILLET, -2))
    }

    @Test fun un_solde_ne_depasse_pas_le_plafond() {
        assertEquals(WalletRules.MAX_BALANCE, Wallet().with(Currency.STATUETTE, Int.MAX_VALUE).statuettes)
    }

    @Test fun modifierUneMonnaieNeToucheJamaisLAutre() {
        assertEquals(Wallet(billets = 7, statuettes = 3), Wallet(5, 3).with(Currency.BILLET, 7))
    }

    @Test fun canAfford_compareAuSoldeDeLaBonneMonnaie() {
        val wallet = Wallet(billets = 10, statuettes = 0)
        assertTrue(wallet.canAfford(Currency.BILLET, 10))
        assertFalse(wallet.canAfford(Currency.BILLET, 11))
        assertFalse(wallet.canAfford(Currency.STATUETTE, 1))
    }
}
