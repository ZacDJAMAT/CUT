package com.saturne.cut.ui.screens.auth

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.DisplayNameIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountErrorMessagesTest {

    @Test
    fun `chaque categorie a un message en francais`() {
        AccountErrorKind.entries.forEach { kind ->
            val message = AccountErrorMessages.forKind(kind)
            assertTrue("$kind sans message", message.isNotBlank())
            // Le nom technique ne doit jamais apparaître au joueur
            assertFalse("$kind expose son nom", message.contains(kind.name))
        }
    }

    @Test
    fun `les identifiants invalides ne disent pas lequel est faux`() {
        assertEquals("E-mail ou mot de passe incorrect.", AccountErrorMessages.forKind(AccountErrorKind.INVALID_CREDENTIALS))
    }

    @Test
    fun `la confirmation par mot de passe parle du mot de passe seul`() {
        assertEquals("Mot de passe incorrect.", AccountErrorMessages.forPasswordConfirmation(AccountErrorKind.INVALID_CREDENTIALS))
        assertEquals(
            AccountErrorMessages.forKind(AccountErrorKind.NETWORK),
            AccountErrorMessages.forPasswordConfirmation(AccountErrorKind.NETWORK),
        )
    }

    @Test
    fun `la connexion Google ne parle pas de mot de passe`() {
        listOf(AccountErrorKind.INVALID_CREDENTIALS, AccountErrorKind.RECENT_LOGIN_REQUIRED).forEach { kind ->
            assertFalse("$kind parle de mot de passe", AccountErrorMessages.forGoogle(kind).contains("mot de passe"))
        }
        assertEquals(
            AccountErrorMessages.forKind(AccountErrorKind.NO_GOOGLE_ACCOUNT),
            AccountErrorMessages.forGoogle(AccountErrorKind.NO_GOOGLE_ACCOUNT),
        )
    }

    @Test
    fun `une adresse deja inscrite renvoie vers le compte CUT`() {
        val message = AccountErrorMessages.forKind(AccountErrorKind.ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL)
        assertTrue(message.contains("compte CUT") && message.contains("mot de passe"))
    }

    @Test
    fun `le message de pseudo rappelle les longueurs`() {
        val message = AccountErrorMessages.forDisplayName(DisplayNameIssue.TOO_LONG)
        assertTrue(message.contains("3") && message.contains("20"))
        assertEquals(message, AccountErrorMessages.forKind(AccountErrorKind.INVALID_DISPLAY_NAME))
    }

    @Test
    fun `reseau et serveur saturé ont des messages distincts`() {
        assertNotEquals(
            AccountErrorMessages.forKind(AccountErrorKind.NETWORK),
            AccountErrorMessages.forKind(AccountErrorKind.TOO_MANY_REQUESTS),
        )
    }
}
