package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AuthMethodTest {

    @Test
    fun `un compte au mot de passe est un compte CUT`() {
        assertEquals(AuthMethod.EMAIL, AuthMethod.fromProviders(listOf("firebase", "password")))
    }

    @Test
    fun `un compte Google est reconnu a son fournisseur`() {
        assertEquals(AuthMethod.GOOGLE, AuthMethod.fromProviders(listOf("firebase", "google.com")))
    }

    @Test
    fun `la methode enregistree se relit, un profil ancien n'en a pas`() {
        AuthMethod.entries.forEach { assertEquals(it, AuthMethod.fromStorage(it.storageKey)) }
        assertNull(AuthMethod.fromStorage(null))
        assertNull(AuthMethod.fromStorage("facebook"))
    }

    @Test
    fun `les valeurs stockees sont celles des regles Firestore`() {
        assertEquals("email", AuthMethod.EMAIL.storageKey)
        assertEquals("google", AuthMethod.GOOGLE.storageKey)
    }

    @Test
    fun `sans fournisseur reconnu on retombe sur le compte CUT`() {
        assertEquals(AuthMethod.EMAIL, AuthMethod.fromProviders(emptyList()))
        assertEquals(AuthMethod.EMAIL, AuthMethod.fromProviders(listOf("firebase")))
    }

    @Test
    fun `les preuves d'identite ne revelent pas leur secret`() {
        assertFalse(ReauthProof.Password("motdepasse").toString().contains("motdepasse"))
        assertFalse(ReauthProof.GoogleToken("jeton").toString().contains("jeton"))
    }
}
