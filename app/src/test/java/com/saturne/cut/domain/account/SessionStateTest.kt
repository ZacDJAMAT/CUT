package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionStateTest {

    private val user = AuthUser("uid", "ana@gmail.com", AuthMethod.GOOGLE, displayName = "Ana Lou")

    private fun profile(name: String) = UserProfile(
        uid = "uid", displayName = name, email = "ana@gmail.com", role = Role.PLAYER, createdAtMillis = null, showcase = null,
    )

    @Test
    fun `en attendant le profil le pseudo affiche est le pseudo par defaut`() {
        assertEquals("Ana Lou", SessionState.SignedIn(user, profile = null).shownDisplayName)
    }

    @Test
    fun `le pseudo du profil l'emporte une fois lu`() {
        assertEquals("Cinephile", SessionState.SignedIn(user, profile("Cinephile")).shownDisplayName)
    }

    @Test
    fun `un pseudo de profil vide garde le pseudo par defaut`() {
        assertEquals("Ana Lou", SessionState.SignedIn(user, profile(" ")).shownDisplayName)
    }
}
