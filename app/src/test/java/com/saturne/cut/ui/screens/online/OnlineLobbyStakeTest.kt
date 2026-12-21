package com.saturne.cut.ui.screens.online

import com.saturne.cut.data.local.SavedMatchSlot
import com.saturne.cut.data.local.SavedOnlineMatch
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.online.MatchStake
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.ui.screens.battle.online.FakeMatchServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/** Mise de la recherche d'adversaire dans le salon : refus sous 50 billets, plafonds posés, règlement après un abandon. */
@OptIn(ExperimentalCoroutinesApi::class)
class OnlineLobbyStakeTest {
    private val dispatcher = StandardTestDispatcher()
    private val deckA = RealDecks.all[0]
    private val deckB = RealDecks.all[1]
    private val server = FakeMatchServer("ZZZZZZ", deckA, deckB).apply { match.value = null }
    private val synced = mutableListOf<String>()
    private var catchUps = 0
    /** Résultat du règlement attendu (fermeture d'un match quitté). */
    private var syncOk = true

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private class Slot(override var current: SavedOnlineMatch? = null) : SavedMatchSlot {
        override val pendingWins = mutableSetOf<String>()
        override fun addPendingWin(code: String) {
            pendingWins += code
        }
        override fun removePendingWin(code: String) {
            pendingWins -= code
        }
    }

    private fun ids(deck: NamedDeck) = deck.cards.map { it.id }

    private suspend fun load(cardIds: List<String>, deckId: String, name: String): NamedDeck? =
        listOf(deckA, deckB).firstOrNull { ids(it) == cardIds }?.copy(id = deckId, name = name)

    private fun lobby(seat: Seat, billets: Int?, slot: Slot = Slot()) = OnlineLobbyViewModel(
        store = server.view(seat),
        accountName = { if (seat == Seat.HOST) FakeMatchServer.NAME_A else FakeMatchServer.NAME_B },
        myDeckIds = { ids(if (seat == Seat.HOST) deckA else deckB) },
        loadDeck = ::load,
        saved = slot,
        random = Random(7),
        newSecret = { if (seat == Seat.HOST) server.hostSecret else server.guestSecret },
        now = { dispatcher.scheduler.currentTime },
        billets = { billets },
        syncStake = { synced += it },
        syncStakeNow = { synced += it; syncOk },
        settleStakes = { catchUps++ },
    )

    @Test
    fun `sous 50 billets, la recherche est refusée sans rien créer`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = 49)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        assertEquals(LobbyStep.Home, host.uiState.value.step)
        assertEquals(LobbyError.Online(OnlineError.NOT_ENOUGH_BILLETS), host.uiState.value.error)
        assertNull(server.match.value)
    }

    @Test
    fun `la recherche pose les plafonds des deux joueurs, la partie lancée porte la mise`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = 150)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        val code = requireNotNull(server.match.value).code
        assertEquals(100, server.match.value?.capA)
        assertEquals(true, server.match.value?.public)

        val guest = lobby(Seat.GUEST, billets = 5000)
        guest.onOpen()
        runCurrent()
        guest.onCodeChange(code)
        guest.onJoin()
        runCurrent()
        advanceTimeBy(TimeUnit.SECONDS.toMillis(OnlineProtocol.MATCHMAKING_POLL_S.toLong()) + 1)
        runCurrent()
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(MatchStatus.PLAYING, server.match.value?.status)
        assertEquals(MatchStake(capA = 100, capB = 200), (host.uiState.value.launch as LobbyLaunch.Start).setup.stake)
        assertEquals(MatchStake(capA = 100, capB = 200), (guest.uiState.value.launch as LobbyLaunch.Start).setup.stake)
    }

    @Test
    fun `un salon misé rejoint par son code sans assez de billets est refusé`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = 500)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        val guest = lobby(Seat.GUEST, billets = 10)
        guest.onOpen()
        runCurrent()
        guest.onCodeChange(requireNotNull(server.match.value).code)
        guest.onJoin()
        runCurrent()
        assertEquals(LobbyError.Online(OnlineError.NOT_ENOUGH_BILLETS), guest.uiState.value.error)
    }

    @Test
    fun `salon entre amis, aucun plafond posé`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = 0)
        host.onOpen()
        runCurrent()
        host.onCreateLobby()
        runCurrent()
        assertNull(server.match.value?.capA)
        assertEquals(false, server.match.value?.public)
    }

    @Test
    fun `abandonner le match enregistré demande le règlement de sa mise`() = runTest(dispatcher) {
        server.match.value = FakeMatchServer("ABC234", deckA, deckB, caps = 200 to 200).match.value
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, hostSecret = null))
        val guest = lobby(Seat.GUEST, billets = 500, slot = slot)
        guest.onOpen()
        runCurrent()
        guest.onDiscardSaved()
        runCurrent()
        assertEquals(listOf("ABC234"), synced)
        assertEquals(Seat.HOST, server.end?.winner)
        assertNull("oublié une fois réglé", slot.current)
    }

    @Test
    fun `règlement en échec, le match quitté reste enregistré pour le rattrapage mais n'est plus proposé`() = runTest(dispatcher) {
        server.match.value = FakeMatchServer("ABC234", deckA, deckB, caps = 200 to 200).match.value
        syncOk = false
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, hostSecret = null, public = true))
        val guest = lobby(Seat.GUEST, billets = 500, slot = slot)
        guest.onOpen()
        runCurrent()
        guest.onDiscardSaved()
        runCurrent()
        assertEquals("ABC234", slot.current?.code)
        assertNull(guest.uiState.value.resumable)
    }

    @Test
    fun `match gagné aux points, il ne s'abandonne pas depuis le salon`() = runTest(dispatcher) {
        server.match.value = FakeMatchServer("ABC234", deckA, deckB, caps = 200 to 200).match.value
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, hostSecret = null, public = true, wonOnScore = true))
        val guest = lobby(Seat.GUEST, billets = 500, slot = slot)
        guest.onOpen()
        runCurrent()
        assertEquals(true, guest.uiState.value.resumeLocked)
        guest.onDiscardSaved()
        runCurrent()
        assertNull(server.end)
        assertEquals("ABC234", slot.current?.code)
    }

    @Test
    fun `rejoindre par code sans profil lu, un salon entre amis passe quand même`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = 0)
        host.onOpen()
        runCurrent()
        host.onCreateLobby()
        runCurrent()
        val guest = lobby(Seat.GUEST, billets = null)
        guest.onOpen()
        runCurrent()
        guest.onCodeChange(requireNotNull(server.match.value).code)
        guest.onJoin()
        runCurrent()
        assertNull(guest.uiState.value.error)
        assertEquals("uid-guest", server.match.value?.guestUid)
    }

    @Test
    fun `profil pas encore lu, la recherche échoue en erreur réseau, pas en manque de billets`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = null)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        assertEquals(LobbyError.Online(OnlineError.NETWORK), host.uiState.value.error)
        assertNull(server.match.value)
    }

    @Test
    fun `ouvrir le salon lance le rattrapage des mises`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, billets = 500)
        host.onOpen()
        runCurrent()
        assertEquals(1, catchUps)
    }

    @Test
    fun `le match de la recherche est gardé comme public, son abandon se confirme`() = runTest(dispatcher) {
        val slot = Slot()
        val host = lobby(Seat.HOST, billets = 500, slot = slot)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        assertEquals(true, slot.current?.public)
        host.onCancel()
        runCurrent()
        val friend = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, hostSecret = null))
        val guest = lobby(Seat.GUEST, billets = 500, slot = friend)
        guest.onOpen()
        assertEquals(false, guest.uiState.value.resumeStaked)
        val staked = lobby(Seat.GUEST, billets = 500, slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, hostSecret = null, public = true)))
        staked.onOpen()
        assertEquals(true, staked.uiState.value.resumeStaked)
    }

    @Test
    fun `match en cours mais expiré, la reprise le referme et règle la mise, sans rien rejouer`() = runTest(dispatcher) {
        server.match.value = FakeMatchServer("ABC234", deckA, deckB, caps = 200 to 200).match.value?.copy(expiresAtMillis = -1)
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, hostSecret = null, public = true, wonOnScore = true))
        val guest = lobby(Seat.GUEST, billets = 500, slot = slot)
        guest.onOpen()
        runCurrent()
        guest.onResumeMatch()
        runCurrent()
        assertNull(slot.current)
        assertEquals(listOf("ABC234"), synced)
        assertNull(guest.uiState.value.launch)
    }
}
