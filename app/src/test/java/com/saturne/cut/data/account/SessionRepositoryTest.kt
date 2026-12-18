package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.ReauthProof
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import com.saturne.cut.domain.social.FakeFriendsStore
import com.saturne.cut.domain.social.SocialError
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
    private val localData = FakeLocalData()
    private val social = FakeFriendsStore()
    private var nextSession = 0

    private val repository = SessionRepository(
        accountsAvailable = true,
        auth = auth, profiles = profiles, remoteCollection = remote,
        localCollection = local, ownership = ownership, scope = scope,
        newSessionId = { "S${++nextSession}" },
        flushTimeout = 50.milliseconds,
        localData = localData,
        social = social,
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
    fun `la premiere connexion remplace la collection invitee par celle du compte`() = runBlocking {
        local.cards.value = listOf(card("a", 2), card("invite", 1))
        localData.decks = 3
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("a", mapOf("X" to 3)), remoteCard("b", mapOf("X" to 1)))

        assertTrue(repository.signIn("joe@cut.fr", "secret").isSuccess)

        // Les cartes invitées ne sont jamais versées dans un compte, ses decks et son tutoriel disparaissent aussi
        val byId = local.cards.value.associateBy { it.id }
        assertEquals(setOf("a", "b"), byId.keys)
        assertEquals(3, byId.getValue("a").count)
        assertEquals(1, byId.getValue("b").count)
        assertEquals(1, localData.purges)
        assertEquals(0, localData.decks)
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
    fun `la suppression efface les donnees sociales du compte`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")

        assertTrue(repository.deleteAccount(ReauthProof.Password("secret")).isSuccess)

        assertEquals(listOf("uid-joe@cut.fr"), social.erased)
    }

    @Test
    fun `le compteur social s'efface apres le profil, avant le compte`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        var profileGone = false
        var accountKept = false
        social.afterProfileCheck = { uid ->
            profileGone = !profiles.created.containsKey(uid)
            accountKept = !auth.deleted
        }

        assertTrue(repository.deleteAccount(ReauthProof.Password("secret")).isSuccess)

        assertEquals(listOf("uid-joe@cut.fr"), social.erasedAfterProfile)
        assertTrue(profileGone)
        assertTrue(accountKept)
    }

    @Test
    fun `un echec de la seconde etape sociale n'empeche pas la suppression`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        social.afterProfileFailure = SocialError.DENIED

        assertTrue(repository.deleteAccount(ReauthProof.Password("secret")).isSuccess)

        assertTrue(auth.deleted)
        assertNull(repository.activeSession.value)
    }

    @Test
    fun `un echec du profil n'appelle pas la seconde etape sociale`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        profiles.deleteFails = true

        assertTrue(repository.deleteAccount(ReauthProof.Password("secret")).isFailure)

        assertTrue(social.erasedAfterProfile.isEmpty())
    }

    @Test
    fun `un echec de l'effacement social garde le profil et rouvre la session`() = runBlocking {
        repository.signIn("joe@cut.fr", "secret")
        local.cards.value = listOf(card("a", 1, dirty = false))
        remote.cards["uid-joe@cut.fr"] = mutableListOf(remoteCard("a", mapOf("S1" to 1)))
        social.eraseFailure = SocialError.NETWORK

        val result = repository.deleteAccount(ReauthProof.Password("secret"))

        assertTrue(result.isFailure)
        assertTrue(profiles.created.containsKey("uid-joe@cut.fr"))
        assertTrue(!auth.deleted)
        assertEquals("uid-joe@cut.fr", repository.activeSession.value?.uid)
        // Cartes déjà effacées du compte : toute la collection locale repart à la reprise
        assertTrue(local.cards.value.all { it.dirty })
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
    fun `un compte puis un autre apres deconnexion ne garde rien du premier`() = runBlocking {
        remote.cards["uid-a@cut.fr"] = mutableListOf(remoteCard("rare", mapOf("X" to 9)))
        remote.cards["uid-b@cut.fr"] = mutableListOf(remoteCard("b", mapOf("Y" to 1)))
        repository.signIn("a@cut.fr", "secret")
        local.cards.value = local.cards.value.map { it.copy(dirty = false) }
        localData.decks = 3
        localData.adoptTutorialProgress(AccountTutorialProgress(stage = 3, starterPacksOpened = 3))

        assertEquals(SignOutResult.Done, repository.signOut())
        assertTrue(local.cards.value.isEmpty())
        assertEquals(0, localData.decks)
        assertEquals(AccountTutorialProgress.NONE, localData.progress)

        assertTrue(repository.signIn("b@cut.fr", "secret").isSuccess)
        assertEquals(listOf("b"), local.cards.value.map { it.id })
        assertEquals(AccountTutorialProgress.NONE, localData.progress)
        assertEquals("uid-b@cut.fr", ownership.owner)
    }

    @Test
    fun `le meme compte rouvert au lancement ne purge rien`() = runBlocking {
        ownership.attach("uid-joe@cut.fr", "S0")
        local.cards.value = listOf(card("a", 4, dirty = false))
        localData.decks = 3
        auth.user.value = AuthUser("uid-joe@cut.fr", "joe@cut.fr")

        repository.start()

        assertEquals(0, localData.purges)
        assertEquals(3, localData.decks)
        assertEquals(1, local.cards.value.size)
    }

    @Test
    fun `l'avancement du tutoriel du compte est repris avant l'ouverture de la session`() = runBlocking {
        profiles.tutorial["uid-joe@cut.fr"] = AccountTutorialProgress(stage = 3, starterPacksOpened = 3)

        assertTrue(repository.signIn("joe@cut.fr", "secret").isSuccess)

        assertEquals(AccountTutorialProgress(stage = 3, starterPacksOpened = 3), localData.progress)
        assertEquals("uid-joe@cut.fr", repository.activeSession.value?.uid)
    }

    @Test
    fun `profil illisible au rattachement - connexion refusee sans rien purger ni redonner les packs`() = runBlocking {
        profiles.tutorial["uid-joe@cut.fr"] = AccountTutorialProgress(stage = 3, starterPacksOpened = 3)
        profiles.serverReadFails = true
        local.cards.value = listOf(card("invite", 1, dirty = false))
        localData.decks = 3

        val result = repository.signIn("joe@cut.fr", "secret")

        assertEquals(AccountErrorKind.NETWORK, result.exceptionOrNull()?.accountErrorKind)
        // Rien n'a été effacé ni rattaché : aucune session, donc aucun tutoriel (ni pack de bienvenue) lancé
        assertEquals(0, localData.purges)
        assertEquals(3, localData.decks)
        assertNull(ownership.owner)
        assertNull(repository.activeSession.value)
        assertNull(auth.user.value)
    }

    @Test
    fun `des cartes non envoyees d'un autre compte bloquent toujours sans rien purger`() = runBlocking {
        ownership.attach("uid-autre", "S0")
        local.cards.value = listOf(card("a", 1, dirty = true))
        localData.decks = 3

        val result = repository.signIn("joe@cut.fr", "secret")

        assertEquals(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED, result.exceptionOrNull()?.accountErrorKind)
        assertEquals(0, localData.purges)
        assertEquals(3, localData.decks)
        assertEquals("uid-autre", ownership.owner)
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
