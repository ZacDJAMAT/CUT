package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AuthMethod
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

/** Connexion avec Google : même chemin que le compte CUT (fusion, garde du compte précédent, déconnexion sur échec). */
class SessionGoogleTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val auth = FakeAuth()
    private val profiles = FakeProfiles()
    private val remote = FakeRemote()
    private val local = FakeLocal()
    private val ownership = FakeOwnership()
    private val credentialState = FakeCredentialState()
    private var nextSession = 0

    private val repository = SessionRepository(
        accountsAvailable = true,
        auth = auth, profiles = profiles, remoteCollection = remote,
        localCollection = local, ownership = ownership, scope = scope,
        newSessionId = { "S${++nextSession}" },
        flushTimeout = 50.milliseconds,
        credentialState = credentialState,
    )

    private val uid = "uid-ana@gmail.com"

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
    fun `la connexion Google reprend la collection du compte et nomme le profil d'apres Google`() = runBlocking {
        val token = auth.googleToken("ana@gmail.com", name = "Ana  de Armas")
        local.cards.value = listOf(card("a", 2))
        remote.cards[uid] = mutableListOf(remoteCard("a", mapOf("X" to 3)))

        assertTrue(repository.signInWithGoogle(token).isSuccess)

        // La collection invitée n'est pas versée dans le compte
        assertEquals(3, local.cards.value.single().count)
        assertEquals(ActiveSession(uid, "S1"), repository.activeSession.value)
        assertEquals(uid, ownership.owner)
        assertEquals("Ana de Armas", profiles.created[uid])
        assertEquals(AuthMethod.GOOGLE, profiles.methods[uid])
        assertEquals(AuthMethod.GOOGLE, (repository.state.value as SessionState.SignedIn).user.method)
    }

    @Test
    fun `un nom Google inexploitable laisse le pseudo tire de l'e-mail`() = runBlocking {
        repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = " A "))

        assertEquals("ana", profiles.created[uid])
    }

    @Test
    fun `un profil existant n'est pas renomme par Google`() = runBlocking {
        profiles.created[uid] = "Cinephile77"

        repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = "Ana"))

        assertEquals("Cinephile77", profiles.created[uid])
    }

    @Test
    fun `les cartes non sauvegardees d'un autre compte bloquent la connexion Google`() = runBlocking {
        ownership.attach("uid-autre", "S0")
        local.cards.value = listOf(card("a", 1, dirty = true))

        val result = repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = "Ana"))

        assertEquals(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED, result.exceptionOrNull()?.accountErrorKind)
        assertNull(auth.user.value)
        assertEquals("uid-autre", ownership.owner)
        assertEquals(1, local.cards.value.single().count)
    }

    @Test
    fun `une fusion impossible deconnecte du compte Google et garde la collection invitee`() = runBlocking {
        local.cards.value = listOf(card("a", 2))
        remote.offline = true

        val result = repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = "Ana"))

        assertEquals(AccountErrorKind.NETWORK, result.exceptionOrNull()?.accountErrorKind)
        assertNull(auth.user.value)
        assertNull(ownership.owner)
        assertNull(repository.activeSession.value)
        assertEquals(2, local.cards.value.single().count)
    }

    @Test
    fun `un jeton refuse ne touche a rien`() = runBlocking {
        local.cards.value = listOf(card("a", 2))

        val result = repository.signInWithGoogle("jeton-inconnu")

        assertEquals(AccountErrorKind.INVALID_CREDENTIALS, result.exceptionOrNull()?.accountErrorKind)
        assertNull(ownership.owner)
        assertEquals(2, local.cards.value.single().count)
    }

    @Test
    fun `la suppression d'un compte Google se confirme par Google`() = runBlocking {
        val token = auth.googleToken("ana@gmail.com", name = "Ana")
        repository.signInWithGoogle(token)

        assertTrue(repository.deleteAccount(ReauthProof.GoogleToken(token)).isSuccess)

        assertTrue(auth.deleted)
        assertNull(ownership.owner)
        assertEquals(1, credentialState.clears)
    }

    @Test
    fun `un autre compte Google ne peut pas confirmer la suppression`() = runBlocking {
        repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = "Ana"))
        remote.cards[uid] = mutableListOf(remoteCard("a", mapOf("S1" to 1)))
        val otherToken = auth.googleToken("bob@gmail.com", name = "Bob")

        val result = repository.deleteAccount(ReauthProof.GoogleToken(otherToken))

        assertEquals(AccountErrorKind.WRONG_ACCOUNT, result.exceptionOrNull()?.accountErrorKind)
        assertTrue(remote.cards.containsKey(uid))
        assertEquals(uid, repository.activeSession.value?.uid)
        assertEquals(0, credentialState.clears)
    }

    @Test
    fun `la deconnexion oublie le compte Google choisi, seulement une fois faite`() = runBlocking {
        repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = "Ana"))
        local.cards.value = listOf(card("a", 1, dirty = true))

        assertEquals(SignOutResult.PendingCards(1), repository.signOut())
        assertEquals(0, credentialState.clears)

        assertEquals(SignOutResult.Done, repository.signOut(force = true))
        assertEquals(1, credentialState.clears)
        assertNull(auth.user.value)
    }
}
