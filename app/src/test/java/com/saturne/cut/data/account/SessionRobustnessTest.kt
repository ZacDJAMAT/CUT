package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.ReauthProof
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Courses et cas de reprise de [SessionRepository] : fusion concurrente, inscription, compte précédent, restauration. */
class SessionRobustnessTest {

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

    // --- B1 : remplacement relu après la lecture réseau ---

    @Test
    fun `une carte invitee obtenue pendant la lecture du compte n'entre pas dans le compte`() = runBlocking {
        local.cards.value = listOf(card("a", 2))
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("a", mapOf("X" to 1)))
        remote.duringFetch = { local.cards.value = local.cards.value + card("pack", 1) }

        assertTrue(repository.signIn("joe@cut.fr", "secret").isSuccess)

        // Le remplacement se fait dans sa propre transaction, après la lecture : rien d'invité ne passe dans le compte
        val byId = local.cards.value.associateBy { it.id }
        assertEquals(setOf("a"), byId.keys)
        assertEquals(1, byId.getValue("a").count)
    }

    // --- A1 : inscription et notification Firebase ---

    @Test
    fun `l'inscription garde le pseudo choisi meme avec le suivi d'authentification actif`() = runBlocking {
        repository.start()

        assertTrue(repository.signUp("joe@cut.fr", "secret", displayName = "Jo la Pellicule").isSuccess)

        assertEquals("Jo la Pellicule", profiles.created["uid-joe@cut.fr"])
        assertEquals("uid-joe@cut.fr", repository.activeSession.value?.uid)
    }

    // --- A3 : cartes d'un compte déconnecté sans prévenir ---

    @Test
    fun `un autre compte est refuse tant que les cartes du precedent ne sont pas envoyees`() = runBlocking {
        ownership.attach("uid-ancien", "S0")
        local.cards.value = listOf(card("a", 3, dirty = true))

        val signIn = repository.signIn("joe@cut.fr", "secret")
        val signUp = repository.signUp("neuf@cut.fr", "secret", displayName = "Nouveau")

        assertEquals(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED, signIn.exceptionOrNull()?.accountErrorKind)
        assertEquals(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED, signUp.exceptionOrNull()?.accountErrorKind)
        assertNull(auth.user.value)
        assertTrue(profiles.created.isEmpty())
        assertEquals("uid-ancien", ownership.owner)
        assertEquals(3, local.cards.value.single().count)
    }

    @Test
    fun `le compte precedent peut se reconnecter et reprendre ses cartes`() = runBlocking {
        ownership.attach("uid-ancien", "S0")
        local.cards.value = listOf(card("a", 3, dirty = true))

        assertTrue(repository.signIn("ancien", "secret").isSuccess)

        assertEquals(ActiveSession("uid-ancien", "S0"), repository.activeSession.value)
        assertTrue(local.cards.value.single().dirty)
    }

    // --- A4 : rattachement impossible au lancement ---

    @Test
    fun `un compte restaure dont la collection ne peut pas etre rattachee est deconnecte`() = runBlocking {
        local.cards.value = listOf(card("a", 2))
        remote.offline = true
        auth.user.value = AuthUser("uid-joe@cut.fr", "joe@cut.fr")

        repository.start()

        assertNull(auth.user.value)
        assertNull(repository.activeSession.value)
        assertEquals(2, local.cards.value.single().count)
    }

    @Test
    fun `un compte restaure est deconnecte si les cartes d'un autre compte attendent`() = runBlocking {
        ownership.attach("uid-ancien", "S0")
        local.cards.value = listOf(card("a", 1, dirty = true))
        auth.user.value = AuthUser("uid-joe@cut.fr", "joe@cut.fr")

        repository.start()

        assertNull(auth.user.value)
        assertEquals("uid-ancien", ownership.owner)
    }

    // --- A6 : suppression interrompue ---

    @Test
    fun `une suppression interrompue apres l'effacement des cartes les renvoie toutes`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        local.cards.value = listOf(card("a", 4, dirty = false).copy(localCount = 1))
        profiles.deleteFails = true

        assertFalse(repository.deleteAccount(ReauthProof.Password("secret")).isSuccess)

        val restored = local.cards.value.single()
        assertEquals(4, restored.localCount)
        assertTrue(restored.dirty)
        assertEquals("uid-joe@cut.fr", repository.activeSession.value?.uid)
    }

    // --- A7 : base restaurée d'une sauvegarde ---

    @Test
    fun `une base restauree repart d'une session neuve sans rien renvoyer`() = runBlocking {
        // Propriétaire sauvegardé, session exclue de la sauvegarde : l'appareil vient d'être restauré
        ownership.owner = "uid-joe@cut.fr"
        local.cards.value = listOf(card("a", 3, dirty = true))

        repository.start()

        val restored = local.cards.value.single()
        assertEquals(0, restored.localCount)
        assertFalse(restored.dirty)
        assertEquals(3, restored.count)
        assertEquals("S1", ownership.session)
        assertEquals("uid-joe@cut.fr", ownership.owner)
    }

    @Test
    fun `apres restauration le meme compte reprend sans refusionner`() = runBlocking {
        ownership.owner = "uid-joe@cut.fr"
        local.cards.value = listOf(card("a", 3, dirty = true))
        remote.offline = true

        assertTrue(repository.signIn("joe@cut.fr", "secret").isSuccess)

        assertEquals(ActiveSession("uid-joe@cut.fr", "S1"), repository.activeSession.value)
        assertEquals(0, local.cards.value.single().localCount)
    }
}
