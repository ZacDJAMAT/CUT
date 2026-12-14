package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountGateTest {
    private val joe = AuthUser("uid-joe", "joe@cut.fr")
    private val signedIn = SessionState.SignedIn(joe, profile = null)

    @Test fun sansFirebase_lAppEnInvite() {
        assertEquals(AppGate.READY, AccountGate.gateOf(SessionState.Unavailable, active = null))
        assertEquals(AccountGate.GUEST_KEY, AccountGate.sessionKeyOf(SessionState.Unavailable, active = null))
    }

    @Test fun personneDeConnecte_ecranDeConnexion() {
        assertEquals(AppGate.SIGN_IN, AccountGate.gateOf(SessionState.Guest, active = null))
        assertNull(AccountGate.sessionKeyOf(SessionState.Guest, active = null))
    }

    @Test fun connecteSansCollectionRattachee_attente() {
        assertEquals(AppGate.LOADING, AccountGate.gateOf(signedIn, active = null))
        assertNull(AccountGate.sessionKeyOf(signedIn, active = null))
    }

    @Test fun sessionDUnAutreCompte_attente() {
        val other = ActiveSession("uid-autre", "S1")
        assertEquals(AppGate.LOADING, AccountGate.gateOf(signedIn, other))
        assertNull(AccountGate.sessionKeyOf(signedIn, other))
    }

    @Test fun sessionDuCompte_lAppSousLaCleDuCompte() {
        val active = ActiveSession("uid-joe", "S1")
        assertEquals(AppGate.READY, AccountGate.gateOf(signedIn, active))
        assertEquals("uid-joe", AccountGate.sessionKeyOf(signedIn, active))
    }
}
