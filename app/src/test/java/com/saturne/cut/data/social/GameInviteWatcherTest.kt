package com.saturne.cut.data.social

import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.social.FakeGameInviteStore
import com.saturne.cut.domain.social.GameInvite
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Pastille des invitations reçues : vivantes seulement, à temps virtuel ; 0 sans magasin et hors session. */
@OptIn(ExperimentalCoroutinesApi::class)
class GameInviteWatcherTest {
    private val sessions = MutableStateFlow<ActiveSession?>(ActiveSession("moi", "s1"))
    private val store = FakeGameInviteStore()
    private val ttl = TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong())

    private fun TestScope.watcher(withStore: Boolean = true) =
        GameInviteWatcher(sessions, if (withStore) store else null, backgroundScope, now = { testScheduler.currentTime })
            .also { it.start() }

    private fun invite(from: String, createdAt: Long?) = GameInvite(from, "Ami $from", "ABC234", createdAtMillis = createdAt)

    @Test
    fun `compte les invitations vivantes, puis les oublie à l'expiration`() = runTest {
        store.incoming.value = listOf(invite("a", 0L), invite("b", 0L), invite("c", -ttl - 1), invite("d", null))
        val watcher = watcher()
        runCurrent()
        assertEquals(2, watcher.count.value)
        store.incoming.value = listOf(invite("a", 0L))
        runCurrent()
        assertEquals(1, watcher.count.value)
        advanceTimeBy(ttl + TimeUnit.MINUTES.toMillis(1))
        runCurrent()
        assertEquals(0, watcher.count.value)
    }

    @Test
    fun `zéro en invité, sans session`() = runTest {
        sessions.value = null
        store.incoming.value = listOf(invite("a", 0L))
        val watcher = watcher()
        runCurrent()
        assertEquals(0, watcher.count.value)
        // La session s'ouvre : le compte suit, puis retombe à 0 à la fermeture
        sessions.value = ActiveSession("moi", "s2")
        runCurrent()
        assertEquals(1, watcher.count.value)
        sessions.value = null
        runCurrent()
        assertEquals(0, watcher.count.value)
    }

    @Test
    fun `zéro sans magasin d'invitations`() = runTest {
        store.incoming.value = listOf(invite("a", 0L))
        val watcher = watcher(withStore = false)
        runCurrent()
        assertEquals(0, watcher.count.value)
    }
}
