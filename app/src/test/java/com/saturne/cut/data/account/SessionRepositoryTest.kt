package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.ReauthProof
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRepositoryTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val auth = FakeAuth()
    private val profiles = FakeProfiles()
    private val remote = FakeRemote()
    private val local = FakeLocal()
    private val ownership = FakeOwnership()
    private var nextSession = 0

    private val repository = SessionRepository(
        accountsAvailable = true,
        auth = auth, profiles = profiles, remoteCollection = remote,
        localCollection = local, ownership = ownership, scope = scope,
        newSessionId = { "S${++nextSession}" },
        flushTimeout = 50.milliseconds,
    )

    @After
    fun tearDown() = scope.cancel()

    private fun card(id: String, count: Int, dirty: Boolean = true) = OwnedCard(
        id = id, count = count, localCount = count, acquiredAt = 10L, mediaType = 0,
        rarityId = 1, notorietyScore = 0.0, title = id, releaseYear = null, dirty = dirty,
    )

    private fun remoteCard(id: String, counts: Map<String, Int>) = RemoteCard(
        id = id, counts = counts, firstAt = counts.mapValues { 5L }, mediaType = 0,
        rarityId = 1, notorietyScore = 0.0, title = id, releaseYear = null,
    )

    @Test
    fun `la premiere connexion fusionne la collection invitee dans le compte`() = runBlocking {
        local.cards.value = listOf(card("a", 2))
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("a", mapOf("X" to 3)), remoteCard("b", mapOf("X" to 1)))

        assertTrue(repository.signIn("joe@cut.fr", "secret").isSuccess)

        val byId = local.cards.value.associateBy { it.id }
        assertEquals(5, byId.getValue("a").count)
        assertEquals(1, byId.getValue("b").count)
        assertEquals(ActiveSession("uid-joe@cut.fr", "S1"), repository.activeSession.value)
        assertEquals("uid-joe@cut.fr", ownership.owner)
        assertEquals("joe", profiles.created["uid-joe@cut.fr"])
        assertEquals(AuthMethod.EMAIL, profiles.methods["uid-joe@cut.fr"])
    }

    @Test
    fun `le meme compte reprend sa session sans refusionner`() = runBlocking {
        ownership.attach("uid-joe@cut.fr", "S0")
        local.cards.value = listOf(card("a", 4))
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("a", mapOf("S0" to 4)))

        repository.signIn("joe@cut.fr", "secret")

        assertEquals(4, local.cards.value.single().count)
        assertEquals("S0", repository.activeSession.value?.sessionId)
    }

    @Test
    fun `un autre compte remplace la collection de l'appareil quand tout est sauvegarde`() = runBlocking {
        ownership.attach("uid-autre", "S0")
        local.cards.value = listOf(card("a", 4, dirty = false))
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("b", mapOf("X" to 1)))

        repository.signIn("joe@cut.fr", "secret")

        assertEquals(listOf("b"), local.cards.value.map { it.id })
        assertEquals("uid-joe@cut.fr", ownership.owner)
    }

    @Test
    fun `une fusion impossible deconnecte et garde la collection invitee`() = runBlocking {
        local.cards.value = listOf(card("a", 2))
        remote.offline = true

        val result = repository.signIn("joe@cut.fr", "secret")

        assertEquals(AccountErrorKind.NETWORK, result.exceptionOrNull()?.accountErrorKind)
        assertNull(auth.user.value)
        assertNull(ownership.owner)
        assertEquals(2, local.cards.value.single().count)
    }

    @Test
    fun `un pseudo invalide est refuse avant toute creation de compte`() = runBlocking {
        val result = repository.signUp("joe@cut.fr", "secret", displayName = " x ")

        assertEquals(AccountErrorKind.INVALID_DISPLAY_NAME, result.exceptionOrNull()?.accountErrorKind)
        assertNull(auth.user.value)
    }

    @Test
    fun `l'inscription garde le pseudo choisi`() = runBlocking {
        repository.signUp("joe@cut.fr", "secret", displayName = "  Jo   la Pellicule ")

        assertEquals("Jo la Pellicule", profiles.created["uid-joe@cut.fr"])
    }

    @Test
    fun `des cartes non envoyees bloquent la deconnexion sauf si elle est forcee`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        local.cards.value = listOf(card("a", 1, dirty = true), card("b", 1, dirty = false))

        assertEquals(SignOutResult.PendingCards(1), repository.signOut())
        assertEquals("uid-joe@cut.fr", auth.user.value?.uid)

        assertEquals(SignOutResult.Done, repository.signOut(force = true))
        assertNull(auth.user.value)
        assertTrue(local.cards.value.isEmpty())
        assertNull(ownership.owner)
        assertNull(repository.activeSession.value)
    }

    @Test
    fun `la deconnexion est immediate quand tout est envoye`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        local.cards.value = listOf(card("a", 1, dirty = false))

        assertEquals(SignOutResult.Done, repository.signOut())
        assertTrue(local.cards.value.isEmpty())
    }

    @Test
    fun `un mauvais mot de passe n'efface rien`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("a", mapOf("S1" to 1)))

        val result = repository.deleteAccount(ReauthProof.Password("faux"))

        assertEquals(AccountErrorKind.INVALID_CREDENTIALS, result.exceptionOrNull()?.accountErrorKind)
        assertTrue(remote.cards.containsKey("uid-joe@cut.fr"))
        assertEquals("uid-joe@cut.fr", repository.activeSession.value?.uid)
    }

    @Test
    fun `la suppression efface le compte et repasse en invite`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        local.cards.value = listOf(card("a", 1))

        assertTrue(repository.deleteAccount(ReauthProof.Password("secret")).isSuccess)

        assertTrue(auth.deleted)
        assertTrue(profiles.created.isEmpty())
        assertTrue(local.cards.value.isEmpty())
        assertNull(ownership.owner)
    }

    @Test
    fun `un compte restaure au lancement rouvre sa session`() = runBlocking {
        ownership.attach("uid-joe@cut.fr", "S0")
        auth.user.value = AuthUser("uid-joe@cut.fr", "joe@cut.fr")

        repository.start()

        assertEquals(ActiveSession("uid-joe@cut.fr", "S0"), repository.activeSession.value)
        assertTrue(repository.state.value is SessionState.SignedIn)
    }

    @Test
    fun `sans Firebase l'etat est indisponible`() {
        val unavailable = SessionRepository(
            accountsAvailable = false, auth = auth, profiles = profiles, remoteCollection = remote,
            localCollection = local, ownership = ownership, scope = scope,
        )
        assertEquals(SessionState.Unavailable, unavailable.state.value)
    }
}
