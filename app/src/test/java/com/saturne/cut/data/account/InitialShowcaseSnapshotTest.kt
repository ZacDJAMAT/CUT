package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.collection.OwnedCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** La vitrine jamais configurée reçoit une photo unique des meilleures cartes, puis ne bouge plus. */
class InitialShowcaseSnapshotTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val user = AuthUser("uid-ana", "ana@cut.fr")
    private val sessions = MutableStateFlow<SessionState>(SessionState.Guest)
    private val active = MutableStateFlow<ActiveSession?>(null)
    private val ranking = MutableStateFlow<List<OwnedCard>>(emptyList())
    private val saved = mutableListOf<List<String>>()
    private var saveResult: Result<Unit> = Result.success(Unit)

    @After
    fun tearDown() = scope.cancel()

    private fun card(id: String, rarityId: Int) = OwnedCard(
        id = id, count = 1, localCount = 1, acquiredAt = 0L, mediaType = 0,
        rarityId = rarityId, notorietyScore = 0.0, title = id, releaseYear = null, dirty = false,
    )

    private fun profile(showcase: List<String>?) = UserProfile(
        uid = user.uid, displayName = "Ana", email = user.email, role = Role.PLAYER,
        createdAtMillis = null, showcase = showcase,
    )

    private fun start() = InitialShowcaseSnapshot(
        sessions, active, ranking, save = { saved += it; saveResult }, scope,
    ).start()

    private fun signIn(showcase: List<String>?, sessionId: String = "S1") {
        active.value = ActiveSession(user.uid, sessionId)
        sessions.value = SessionState.SignedIn(user, profile(showcase))
    }

    @Test
    fun `une vitrine jamais configuree recoit une seule photo des meilleures cartes`() {
        ranking.value = (1..7).map { card("c$it", rarityId = it % 5 + 1) }
        start()
        signIn(showcase = null)

        // Un pack ouvert ensuite, avec une meilleure carte : la vitrine ne bouge pas
        ranking.value = ranking.value + card("mythique", rarityId = 6)

        assertEquals(1, saved.size)
        assertEquals(5, saved.single().size)
        assertTrue("mythique" !in saved.single())
    }

    @Test
    fun `une vitrine deja configuree, meme vide, n'est jamais remplacee`() {
        ranking.value = listOf(card("a", 3))
        start()
        signIn(showcase = emptyList())

        assertTrue(saved.isEmpty())
    }

    @Test
    fun `sans carte rien n'est enregistre, la photo attend la premiere carte`() {
        start()
        signIn(showcase = null)
        assertTrue(saved.isEmpty())

        ranking.value = listOf(card("a", 3))

        assertEquals(listOf(listOf("a")), saved)
    }

    @Test
    fun `un echec n'est pas relance dans la meme session`() {
        saveResult = Result.failure(AccountException(AccountErrorKind.PERMISSION_DENIED))
        ranking.value = listOf(card("a", 3))
        start()
        signIn(showcase = null)
        ranking.value = listOf(card("a", 3), card("b", 2))
        sessions.value = SessionState.SignedIn(user, profile(null))

        assertEquals(1, saved.size)
    }

    @Test
    fun `rien avant l'ouverture de la session`() {
        ranking.value = listOf(card("a", 3))
        start()
        sessions.value = SessionState.SignedIn(user, profile(null))

        assertTrue(saved.isEmpty())
    }
}
