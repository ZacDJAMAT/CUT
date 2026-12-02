package com.saturne.cut.ui.screens.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SignInValidationTest {

    private val signIn = SignInUiState(email = "jean@cut.fr", password = "x")
    private val signUp = SignInUiState(mode = SignInMode.SIGN_UP, email = "jean@cut.fr", password = "secret", displayName = "Jean")

    @Test
    fun `une connexion complete peut partir, quel que soit le mot de passe`() {
        // La longueur minimale ne concerne que la création : un ancien mot de passe court doit rester utilisable
        assertNull(SignInValidation.submitIssue(signIn))
    }

    @Test
    fun `l'e-mail puis le mot de passe sont exiges`() {
        assertEquals("Saisissez votre adresse e-mail.", SignInValidation.submitIssue(signIn.copy(email = "  ")))
        assertEquals("Saisissez votre mot de passe.", SignInValidation.submitIssue(signIn.copy(password = "")))
    }

    @Test
    fun `la creation exige un mot de passe de six caracteres`() {
        assertNotNull(SignInValidation.submitIssue(signUp.copy(password = "12345")))
        assertNull(SignInValidation.submitIssue(signUp.copy(password = "123456")))
    }

    @Test
    fun `la creation exige un pseudo valide`() {
        assertNotNull(SignInValidation.submitIssue(signUp.copy(displayName = "ab")))
        assertNotNull(SignInValidation.submitIssue(signUp.copy(displayName = "a".repeat(21))))
        assertNull(SignInValidation.submitIssue(signUp.copy(displayName = "  Jean   Luc ")))
    }

    @Test
    fun `la reinitialisation exige une adresse`() {
        assertNotNull(SignInValidation.resetIssue(""))
        assertNull(SignInValidation.resetIssue("jean@cut.fr"))
    }
}
