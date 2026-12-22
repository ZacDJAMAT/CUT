package com.saturne.cut.ui.screens.online

import com.saturne.cut.data.local.SavedMatchSlot
import com.saturne.cut.data.local.SavedOnlineMatch
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchSeed
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.OpenLobby
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.ui.screens.battle.online.FakeMatchServer
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Salon du combat en ligne sur le serveur en mémoire ([FakeMatchServer]), à temps virtuel : création, arrivée de
 * l'invité, refus du serveur, délais (salon expiré, hôte muet), annulation et reprise. Les attentes ont des délais :
 * on avance avec `runCurrent` (et `advanceTimeBy` pour les faire expirer), jamais jusqu'à l'inactivité.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnlineLobbyViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val deckA = RealDecks.all[0]
    private val deckB = RealDecks.all[1]

    /** Serveur sans match : le salon le crée. */
    private val server = FakeMatchServer("ZZZZZZ", deckA, deckB).apply { match.value = null }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private class Slot(override var current: SavedOnlineMatch? = null) : SavedMatchSlot

    private fun ids(deck: NamedDeck) = deck.cards.map { it.id }

    /** Chargeur de decks : seuls les deux decks du serveur sont valides. */
    private suspend fun load(cardIds: List<String>, deckId: String, name: String): NamedDeck? =
        listOf(deckA, deckB).firstOrNull { ids(it) == cardIds }?.copy(id = deckId, name = name)

    private fun lobby(
        seat: Seat,
        slot: Slot = Slot(),
        store: OnlineMatchStore? = server.view(seat),
        name: String? = if (seat == Seat.HOST) FakeMatchServer.NAME_A else FakeMatchServer.NAME_B,
        deck: List<String>? = ids(if (seat == Seat.HOST) deckA else deckB),
        random: Random = Random(SEED),
    ) = OnlineLobbyViewModel(
        store = store,
        accountName = { name },
        myDeckIds = { deck },
        loadDeck = ::load,
        saved = slot,
        random = random,
        newSecret = { if (seat == Seat.HOST) server.hostSecret else server.guestSecret },
        now = { dispatcher.scheduler.currentTime },
    )

    private val OnlineLobbyViewModel.ui: OnlineLobbyUiState get() = uiState.value

    private fun OnlineLobbyViewModel.error(): OnlineError? = (ui.error as? LobbyError.Online)?.error

    /** Un hôte qui a créé son salon ; rend le ViewModel et le code. */
    private fun TestScope.hosting(slot: Slot = Slot()): Pair<OnlineLobbyViewModel, String> {
        val host = lobby(Seat.HOST, slot)
        host.onOpen()
        runCurrent()
        host.onCreateLobby()
        runCurrent()
        return host to (host.ui.step as LobbyStep.Hosting).code
    }

    private fun TestScope.join(code: String, slot: Slot = Slot(), store: OnlineMatchStore = server.view(Seat.GUEST)): OnlineLobbyViewModel {
        val guest = lobby(Seat.GUEST, slot, store)
        guest.onOpen()
        runCurrent()
        guest.onCodeChange(code)
        guest.onJoin()
        runCurrent()
        return guest
    }

    @Test
    fun `l'hôte crée, l'invité rejoint, les deux lancent la même partie`() = runTest(dispatcher) {
        val hostSlot = Slot()
        val (host, code) = hosting(hostSlot)
        assertEquals(READY, host.ui.access)
        assertEquals(OnlineProtocol.CODE_LENGTH, code.length)
        // Enregistré dès que le match existe, avec le secret pas encore révélé
        assertEquals(SavedOnlineMatch(code, Seat.HOST, server.hostSecret), hostSlot.current)
        assertEquals(MatchSeed.commit(code, server.hostSecret), server.match.value?.seedHash)

        val guestSlot = Slot()
        val guest = join(code.lowercase(), guestSlot)
        runCurrent()

        val seed = MatchSeed.combine(code, server.hostSecret, server.guestSecret)
        val hostLaunch = host.ui.launch as LobbyLaunch.Start
        val guestLaunch = guest.ui.launch as LobbyLaunch.Start
        assertEquals(seed, hostLaunch.setup.seed)
        assertEquals(seed, guestLaunch.setup.seed)
        assertEquals(Seat.HOST, hostLaunch.setup.seat)
        assertEquals(Seat.GUEST, guestLaunch.setup.seat)
        assertEquals(FakeMatchServer.NAME_B, hostLaunch.setup.opponentName)
        assertEquals(FakeMatchServer.NAME_A, guestLaunch.setup.opponentName)
        assertEquals(deckB.cards, hostLaunch.setup.deckB.cards)
        assertEquals(MatchStatus.PLAYING, server.match.value?.status)
        assertEquals(SavedOnlineMatch(code, Seat.GUEST, null), guestSlot.current)

        // Lancé une seule fois
        host.onLaunchHandled()
        assertNull(host.ui.launch)
        assertEquals(LobbyStep.Home, host.ui.step)
        // La fin du match oublie le match enregistré
        host.onMatchClosed()
        assertNull(hostSlot.current)
    }

    @Test
    fun `l'invité attend le reveal de l'hôte`() = runTest(dispatcher) {
        // Hôte d'un autre appareil, sans ViewModel ici : il ne révèle qu'à la main
        server.view(Seat.HOST).create("ABC234", FakeMatchServer.NAME_A, ids(deckA), MatchSeed.commit("ABC234", server.hostSecret))
        val guest = join("ABC234")
        assertEquals(LobbyStep.AwaitingHost("ABC234", FakeMatchServer.NAME_A), guest.ui.step)
        assertNull(guest.ui.launch)
        server.view(Seat.HOST).reveal("ABC234", server.hostSecret)
        runCurrent()
        assertEquals(MatchSeed.combine("ABC234", server.hostSecret, server.guestSecret), (guest.ui.launch as LobbyLaunch.Start).setup.seed)
    }

    @Test
    fun `un code saisi incomplet ne rejoint rien`() = runTest(dispatcher) {
        val guest = lobby(Seat.GUEST)
        guest.onOpen()
        runCurrent()
        guest.onCodeChange("ab-c 2")
        assertEquals("ABC2", guest.ui.codeInput)
        assertFalse(guest.ui.codeComplete)
        guest.onJoin()
        runCurrent()
        assertEquals(LobbyStep.Home, guest.ui.step)
        guest.onCodeChange("abc2345678")
        assertEquals("ABC234", guest.ui.codeInput)
    }

    @Test
    fun `code inconnu`() = runTest(dispatcher) {
        val slot = Slot()
        val guest = join("ABC234", slot)
        assertEquals(OnlineError.CODE_UNKNOWN, guest.error())
        assertEquals(LobbyStep.Home, guest.ui.step)
        assertNull(slot.current)
    }

    @Test
    fun `match plein`() = runTest(dispatcher) {
        val (_, code) = hosting()
        join(code)
        val third = join(code)
        assertEquals(OnlineError.MATCH_FULL, third.error())
    }

    @Test
    fun `version différente`() = runTest(dispatcher) {
        val (_, code) = hosting()
        server.match.value = server.match.value?.copy(rulesVersion = OnlineProtocol.RULES_VERSION + 1)
        val guest = join(code)
        assertEquals(OnlineError.VERSION_MISMATCH, guest.error())
    }

    @Test
    fun `salon expiré côté serveur`() = runTest(dispatcher) {
        val (_, code) = hosting()
        server.lobbyExpired = true
        assertEquals(OnlineError.EXPIRED, join(code).error())
    }

    @Test
    fun `hôte muet après l'arrivée de l'invité`() = runTest(dispatcher) {
        server.view(Seat.HOST).create("ABC234", FakeMatchServer.NAME_A, ids(deckA), MatchSeed.commit("ABC234", server.hostSecret))
        val slot = Slot()
        val guest = join("ABC234", slot)
        advanceTimeBy(OnlineLobbyViewModel.HOST_REVEAL_MS + 1)
        runCurrent()
        assertEquals(OnlineError.HOST_SILENT, guest.error())
        assertNull(slot.current)
        // Fermé sans vainqueur : la partie n'avait pas commencé
        assertEquals(MatchEnd(EndReason.ABANDON, winner = null), server.end)
    }

    @Test
    fun `code déjà pris, un autre code est tiré sans erreur`() = runTest(dispatcher) {
        val first = OnlineProtocol.newCode(Random(SEED))
        server.takenCodes += first
        val (host, code) = hosting()
        assertNotEquals(first, code)
        assertNull(host.ui.error)
    }

    @Test
    fun `codes toujours pris, erreur après quelques essais`() = runTest(dispatcher) {
        val random = Random(SEED)
        repeat(10) { server.takenCodes += OnlineProtocol.newCode(random) }
        val host = lobby(Seat.HOST)
        host.onCreateLobby()
        runCurrent()
        assertEquals(OnlineError.CODE_TAKEN, host.error())
        assertEquals(LobbyStep.Home, host.ui.step)
    }

    @Test
    fun `annuler le salon le ferme sans vainqueur`() = runTest(dispatcher) {
        val slot = Slot()
        val (host, _) = hosting(slot)
        host.onCancel()
        runCurrent()
        assertEquals(LobbyStep.Home, host.ui.step)
        assertNull(slot.current)
        assertEquals(MatchEnd(EndReason.ABANDON, winner = null), server.end)
    }

    @Test
    fun `l'invité qui part avant le reveal ferme le match sans vainqueur`() = runTest(dispatcher) {
        server.view(Seat.HOST).create("ABC234", FakeMatchServer.NAME_A, ids(deckA), MatchSeed.commit("ABC234", server.hostSecret))
        val guest = join("ABC234")
        guest.onLeave()
        runCurrent()
        assertEquals(MatchEnd(EndReason.ABANDON, winner = null), server.end)
    }

    @Test
    fun `salon sans invité expiré`() = runTest(dispatcher) {
        val slot = Slot()
        val (host, _) = hosting(slot)
        advanceTimeBy(TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong()) - 1)
        runCurrent()
        assertTrue(host.ui.step is LobbyStep.Hosting)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(OnlineError.EXPIRED, host.error())
        assertNull(slot.current)
        assertEquals(MatchEnd(EndReason.ABANDON, winner = null), server.end)
    }

    @Test
    fun `deck adverse refusé, le match se ferme avant le reveal`() = runTest(dispatcher) {
        val slot = Slot()
        val (host, code) = hosting(slot)
        val guest = lobby(Seat.GUEST, deck = ids(deckA).reversed())
        guest.onCodeChange(code)
        guest.onJoin()
        runCurrent()
        assertEquals(OnlineError.INVALID_DECK, host.error())
        assertNull(server.match.value?.hostSecret)
        assertEquals(MatchEnd(EndReason.ABANDON, winner = null), server.end)
        assertNull(slot.current)
    }

    @Test
    fun `reprise d'une partie commencée`() = runTest(dispatcher) {
        val playing = FakeMatchServer("ABC234", deckA, deckB)
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, null))
        val vm = lobby(Seat.GUEST, slot, store = playing.view(Seat.GUEST))
        vm.onOpen()
        runCurrent()
        assertEquals("ABC234", vm.ui.resumable)
        vm.onResumeMatch()
        runCurrent()
        val resume = (vm.ui.launch as LobbyLaunch.Resume).resume
        assertEquals(playing.seed, resume.setup.seed)
        assertEquals(Seat.GUEST, resume.setup.seat)
    }

    @Test
    fun `match enregistré, il est à reprendre dès la création du salon, sans action du joueur`() = runTest(dispatcher) {
        val playing = FakeMatchServer("ABC234", deckA, deckB)
        val vm = lobby(Seat.GUEST, Slot(SavedOnlineMatch("ABC234", Seat.GUEST, null)), store = playing.view(Seat.GUEST))
        assertEquals("ABC234", vm.ui.resumable)
        // Ce que fait l'écran du salon dès que l'accès est prêt
        vm.onOpen()
        runCurrent()
        vm.onResumeMatch()
        runCurrent()
        assertTrue(vm.ui.launch is LobbyLaunch.Resume)
        assertNull(vm.ui.resumable)
    }

    @Test
    fun `match à reprendre, ni recherche, ni salon, ni code pour en commencer un autre`() = runTest(dispatcher) {
        val playing = FakeMatchServer("ABC234", deckA, deckB)
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, null))
        val vm = lobby(Seat.GUEST, slot, store = playing.view(Seat.GUEST))
        vm.onOpen()
        runCurrent()
        vm.onFindMatch()
        vm.onCreateLobby()
        vm.onCodeChange("ZZZZZZ")
        vm.onJoin()
        runCurrent()
        assertEquals(LobbyStep.Home, vm.ui.step)
        assertEquals("ABC234", slot.current?.code)
        assertEquals("ABC234", vm.ui.resumable)
    }

    @Test
    fun `match disparu du serveur, oublié et la main est rendue`() = runTest(dispatcher) {
        val gone = FakeMatchServer("ABC234", deckA, deckB).apply { match.value = null }
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, null))
        val vm = lobby(Seat.GUEST, slot, store = gone.view(Seat.GUEST))
        vm.onResumeMatch()
        runCurrent()
        assertNull(slot.current)
        assertNull(vm.ui.resumable)
        assertEquals(LobbyStep.Home, vm.ui.step)
        // Plus rien à reprendre : l'écran ne relance pas la reprise
        vm.onResumeMatch()
        runCurrent()
        assertEquals(LobbyStep.Home, vm.ui.step)
    }

    @Test
    fun `match gagné aux points, pas repris d'office`() = runTest(dispatcher) {
        val playing = FakeMatchServer("ABC234", deckA, deckB)
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.GUEST, null, public = true, wonOnScore = true))
        val vm = lobby(Seat.GUEST, slot, store = playing.view(Seat.GUEST))
        assertNull(vm.ui.resumable)
        vm.onResumeMatch()
        runCurrent()
        assertNull(vm.ui.launch)
        assertEquals(LobbyStep.Home, vm.ui.step)
    }

    @Test
    fun `reprise d'un salon qui attend encore son invité`() = runTest(dispatcher) {
        server.createdAtMillis = 0L
        server.view(Seat.HOST).create("ABC234", FakeMatchServer.NAME_A, ids(deckA), MatchSeed.commit("ABC234", server.hostSecret))
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.HOST, server.hostSecret))
        val host = lobby(Seat.HOST, slot)
        host.onResumeMatch()
        runCurrent()
        assertEquals(LobbyStep.Hosting("ABC234"), host.ui.step)
        join("ABC234")
        runCurrent()
        assertTrue(host.ui.launch is LobbyLaunch.Start)
    }

    @Test
    fun `reprise d un match terminé, oublié`() = runTest(dispatcher) {
        val finished = FakeMatchServer("ABC234", deckA, deckB)
        finished.match.value = finished.match.value?.copy(status = MatchStatus.FINISHED, end = MatchEnd(EndReason.SCORE, Seat.HOST))
        val slot = Slot(SavedOnlineMatch("ABC234", Seat.HOST, null))
        val vm = lobby(Seat.HOST, slot, store = finished.view(Seat.HOST))
        vm.onResumeMatch()
        runCurrent()
        assertEquals(LobbyError.MatchClosed, vm.ui.error)
        assertNull(slot.current)
        assertNull(vm.ui.resumable)
    }

    @Test
    fun `non connecté`() = runTest(dispatcher) {
        val vm = lobby(Seat.HOST, name = null)
        vm.onOpen()
        runCurrent()
        assertEquals(LobbyAccess.NOT_SIGNED_IN, vm.ui.access)
        vm.onCreateLobby()
        runCurrent()
        assertNull(server.match.value)
    }

    @Test
    fun `deck pas prêt`() = runTest(dispatcher) {
        val vm = lobby(Seat.HOST, deck = null)
        vm.onOpen()
        runCurrent()
        assertEquals(LobbyAccess.DECK_NOT_READY, vm.ui.access)
        vm.onCreateLobby()
        runCurrent()
        assertNull(server.match.value)
        assertEquals(LobbyStep.Home, vm.ui.step)
    }

    @Test
    fun `la recherche ouvre un salon, et un adversaire qui arrive lance la partie`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        assertEquals(LobbyStep.Searching, host.ui.step)
        val code = server.match.value!!.code
        join(code)
        advanceTimeBy(TimeUnit.SECONDS.toMillis(OnlineProtocol.MATCHMAKING_POLL_S.toLong()) + 1)
        runCurrent()
        // L'adversaire trouvé s'affiche un instant avant le lancement
        assertEquals(FakeMatchServer.NAME_B, host.ui.searchOpponent)
        advanceTimeBy(2_000)
        runCurrent()
        assertTrue(host.ui.launch is LobbyLaunch.Start)
    }

    @Test
    fun `la recherche lancée dès l'ouverture de l'écran attend la vérification des droits`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST)
        host.onOpen()
        host.onFindMatch()
        runCurrent()
        assertEquals(LobbyStep.Searching, host.ui.step)
        assertEquals(READY, host.ui.access)
        assertNotEquals(null, server.match.value)
    }

    @Test
    fun `la recherche rejoint un salon public déjà ouvert`() = runTest(dispatcher) {
        val other = FakeMatchServer("ABC234", deckA, deckB)
        other.match.value = other.match.value!!.copy(guestUid = null, guestName = null, guestDeck = null, guestSecret = null, hostSecret = null, status = MatchStatus.WAITING, createdAtMillis = 0L)
        other.openLobbies = listOf(OpenLobby("ABC234", "uid-host", 0L))
        val guest = lobby(Seat.GUEST, store = other.view(Seat.GUEST))
        guest.onOpen()
        runCurrent()
        guest.onFindMatch()
        runCurrent()
        assertEquals(FakeMatchServer.NAME_A, guest.ui.searchOpponent)
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(LobbyStep.AwaitingHost("ABC234", FakeMatchServer.NAME_A), guest.ui.step)
    }

    @Test
    fun `une lecture en cache d'avant l'arrivée ne ferme pas le match rejoint par la recherche`() = runTest(dispatcher) {
        val other = FakeMatchServer("ABC234", deckA, deckB)
        val waiting = other.match.value!!.copy(guestUid = null, guestName = null, guestDeck = null, guestSecret = null, hostSecret = null, status = MatchStatus.WAITING, createdAtMillis = 0L)
        other.match.value = waiting
        other.openLobbies = listOf(OpenLobby("ABC234", "uid-host", 0L))
        val server = other.view(Seat.GUEST)
        // Comme Firestore : la première valeur écoutée est le salon tel que la recherche l'a lu
        val cached = object : OnlineMatchStore by server {
            override fun observe(code: String) = server.observe(code).onStart { emit(waiting) }
        }
        val guest = lobby(Seat.GUEST, store = cached)
        guest.onFindMatch()
        advanceTimeBy(2_000)
        runCurrent()
        assertEquals(LobbyStep.AwaitingHost("ABC234", FakeMatchServer.NAME_A), guest.ui.step)
        assertEquals(null, guest.ui.error)
    }

    @Test
    fun `un salon listé qui refuse l'entrée n'est pas réessayé en boucle`() = runTest(dispatcher) {
        val full = FakeMatchServer("ABC234", deckA, deckB)
        // Salon déjà fini : l'entrée échoue (complet) alors qu'il est encore listé
        full.openLobbies = listOf(OpenLobby("ABC234", "uid-host", 0L))
        val guest = lobby(Seat.GUEST, store = full.view(Seat.GUEST))
        guest.onOpen()
        runCurrent()
        guest.onFindMatch()
        runCurrent()
        // La recherche continue avec son propre salon au lieu de retenter le même
        assertEquals(LobbyStep.Searching, guest.ui.step)
        assertEquals(MatchStatus.WAITING, full.match.value?.status)
    }

    @Test
    fun `sans adversaire dans le délai, la recherche ferme son salon et le dit`() = runTest(dispatcher) {
        val slot = Slot()
        val host = lobby(Seat.HOST, slot)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        advanceTimeBy(TimeUnit.SECONDS.toMillis(OnlineProtocol.MATCHMAKING_TIMEOUT_S.toLong()) + 1)
        runCurrent()
        assertEquals(LobbyStep.Home, host.ui.step)
        assertEquals(LobbyError.NoOpponent, host.ui.error)
        assertEquals(MatchStatus.FINISHED, server.match.value?.status)
        assertNull(slot.current)
    }

    @Test
    fun `annuler la recherche ferme le salon ouvert`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST)
        host.onOpen()
        runCurrent()
        host.onFindMatch()
        runCurrent()
        host.onCancel()
        runCurrent()
        assertEquals(LobbyStep.Home, host.ui.step)
        assertEquals(MatchStatus.FINISHED, server.match.value?.status)
    }

    @Test
    fun `sans comptes`() = runTest(dispatcher) {
        val vm = lobby(Seat.HOST, store = null)
        vm.onOpen()
        runCurrent()
        assertEquals(LobbyAccess.NO_ACCOUNTS, vm.ui.access)
    }

    private companion object {
        const val SEED = 7
        val READY = LobbyAccess.READY
    }
}
