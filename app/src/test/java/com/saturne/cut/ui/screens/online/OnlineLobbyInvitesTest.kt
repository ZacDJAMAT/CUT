package com.saturne.cut.ui.screens.online

import com.saturne.cut.data.local.SavedMatchSlot
import com.saturne.cut.data.local.SavedOnlineMatch
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.domain.social.FakeGameInviteStore
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.battle.online.MatchSeed
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.liveOnly
import com.saturne.cut.ui.screens.battle.online.FakeMatchServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Invitations entre amis dans le salon, sur le serveur de matchs en mémoire et les faux stores sociaux : l'invitation
 * porte le code du salon, l'accepter passe par `join`, et les invitations de l'hôte sont retirées à la fermeture du salon.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OnlineLobbyInvitesTest {
    private val dispatcher = StandardTestDispatcher()
    private val deckA = RealDecks.all[0]
    private val deckB = RealDecks.all[1]
    private val server = FakeMatchServer("ZZZZZZ", deckA, deckB).apply { match.value = null }

    /** Invitations de l'hôte (compte HOST_UID) et de l'invité (compte GUEST_UID). */
    private val hostInvites = FakeGameInviteStore(uid = HOST_UID)
    private val guestInvites = FakeGameInviteStore(uid = GUEST_UID)
    private val hostFriends = MutableStateFlow(listOf(Friend(GUEST_UID, "Margot"), Friend("autre", "Lucie")))

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    private class Slot(override var current: SavedOnlineMatch? = null) : SavedMatchSlot

    private fun ids(deck: NamedDeck) = deck.cards.map { it.id }

    private suspend fun load(cardIds: List<String>, deckId: String, name: String): NamedDeck? =
        listOf(deckA, deckB).firstOrNull { ids(it) == cardIds }?.copy(id = deckId, name = name)

    /** [invites] : faux magasin du compte ; ses invitations reçues passent par le même filtre que l'écoute de l'app. */
    private fun lobby(seat: Seat, invites: FakeGameInviteStore?, deck: List<String>? = ids(if (seat == Seat.HOST) deckA else deckB)) =
        OnlineLobbyViewModel(
            store = server.view(seat),
            accountName = { if (seat == Seat.HOST) FakeMatchServer.NAME_A else FakeMatchServer.NAME_B },
            myDeckIds = { deck },
            loadDeck = ::load,
            saved = Slot(),
            random = Random(SEED),
            newSecret = { if (seat == Seat.HOST) server.hostSecret else server.guestSecret },
            now = { dispatcher.scheduler.currentTime },
            invites = invites,
            incomingInvites = invites?.incoming?.liveOnly(now = { dispatcher.scheduler.currentTime }) ?: emptyFlow(),
            friends = if (seat == Seat.HOST) hostFriends else MutableStateFlow(emptyList()),
            myUid = { if (seat == Seat.HOST) HOST_UID else GUEST_UID },
        )

    private val OnlineLobbyViewModel.ui: OnlineLobbyUiState get() = uiState.value

    private fun TestScope.hosting(invites: FakeGameInviteStore? = hostInvites): Pair<OnlineLobbyViewModel, String> {
        val host = lobby(Seat.HOST, invites)
        host.onOpen()
        runCurrent()
        host.onCreateLobby()
        runCurrent()
        return host to (host.ui.step as LobbyStep.Hosting).code
    }

    /** Hôte qui a invité Margot dans son salon. */
    private fun TestScope.hostingWithInvite(): Pair<OnlineLobbyViewModel, String> {
        val (host, code) = hosting()
        host.onInviteFriend(GUEST_UID)
        runCurrent()
        return host to code
    }

    @Test
    fun `l'invitation porte le code du salon et l'ami passe à « Invité »`() = runTest(dispatcher) {
        val (host, code) = hosting()
        assertEquals(listOf(InvitableFriend(GUEST_UID, "Margot"), InvitableFriend("autre", "Lucie")), host.ui.friends)
        host.onInviteFriend(GUEST_UID)
        runCurrent()
        assertEquals(listOf(Triple(GUEST_UID, code, FakeMatchServer.NAME_A)), hostInvites.sent)
        assertTrue(host.ui.friends.first { it.uid == GUEST_UID }.sent)
        assertFalse(host.ui.friends.first { it.uid == "autre" }.sent)
        assertEquals(InviteNotice.Sent("Margot"), host.ui.inviteNotice)
    }

    @Test
    fun `défier crée le salon et y invite l'ami tout de suite`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, hostInvites)
        host.onOpen()
        runCurrent()
        host.onChallenge(GUEST_UID)
        runCurrent()
        val code = (host.ui.step as LobbyStep.Hosting).code
        assertEquals(listOf(Triple(GUEST_UID, code, FakeMatchServer.NAME_A)), hostInvites.sent)
        assertTrue(host.ui.friends.first { it.uid == GUEST_UID }.sent)
        assertEquals(FakeMatchServer.NAME_A, host.ui.hostName)
        assertTrue(host.ui.hostingExpiresAtMillis != null)
    }

    @Test
    fun `défier un ami après un salon annulé n'invite pas l'ami d'avant`() = runTest(dispatcher) {
        val (host, _) = hosting()
        host.onCancel()
        runCurrent()
        host.onCreateLobby()
        runCurrent()
        assertTrue(hostInvites.sent.isEmpty())
    }

    @Test
    fun `défier un ami déjà en partie prévient, sans salon ni invitation`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, hostInvites)
        host.onOpen()
        runCurrent()
        hostInvites.busy += GUEST_UID
        var started = false
        host.onChallenge(GUEST_UID) { started = true }
        runCurrent()
        assertFalse(started)
        assertEquals(LobbyStep.Home, host.ui.step)
        assertEquals(InviteNotice.Failed(SocialError.FRIEND_BUSY), host.ui.inviteNotice)
        assertTrue(hostInvites.sent.isEmpty())
    }

    @Test
    fun `défier est sans effet quand le salon n'est pas à l'accueil`() = runTest(dispatcher) {
        val (host, _) = hosting()
        host.onChallenge("autre")
        runCurrent()
        assertTrue(hostInvites.sent.isEmpty())
    }

    @Test
    fun `invitation refusée par les règles`() = runTest(dispatcher) {
        val (host, _) = hosting()
        hostInvites.failure = SocialError.TOO_SOON
        host.onInviteFriend(GUEST_UID)
        runCurrent()
        assertEquals(InviteNotice.Failed(SocialError.TOO_SOON), host.ui.inviteNotice)
        assertFalse(host.ui.friends.first { it.uid == GUEST_UID }.sent)
        assertTrue(host.ui.step is LobbyStep.Hosting)
    }

    @Test
    fun `accepter rejoint le salon par join(code) puis retire l'invitation`() = runTest(dispatcher) {
        val (host, code) = hosting()
        val invite = GameInvite(HOST_UID, FakeMatchServer.NAME_A, code, createdAtMillis = 0L)
        guestInvites.incoming.value = listOf(invite)
        val guest = lobby(Seat.GUEST, guestInvites)
        guest.onOpen()
        runCurrent()
        assertEquals(listOf(invite), guest.ui.invites)
        guest.onAcceptInvite(invite)
        runCurrent()
        // Le chemin de la saisie du code : place prise, decks vérifiés, partie lancée des deux côtés
        assertEquals(MatchStatus.PLAYING, server.match.value?.status)
        assertTrue(guest.ui.launch is LobbyLaunch.Start)
        assertTrue(host.ui.launch is LobbyLaunch.Start)
        assertTrue(guestInvites.incoming.value.isEmpty())
        assertTrue(guest.ui.invites.isEmpty())
    }

    @Test
    fun `refuser retire l'invitation`() = runTest(dispatcher) {
        val invite = GameInvite(HOST_UID, FakeMatchServer.NAME_A, "ABC234", createdAtMillis = 0L)
        guestInvites.incoming.value = listOf(invite)
        val guest = lobby(Seat.GUEST, guestInvites)
        guest.onOpen()
        runCurrent()
        guest.onDeclineInvite(invite)
        runCurrent()
        assertTrue(guestInvites.incoming.value.isEmpty())
        assertTrue(guest.ui.invites.isEmpty())
        assertNull(server.match.value)
    }

    @Test
    fun `invitation périmée masquée`() = runTest(dispatcher) {
        val ttl = TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong())
        val live = GameInvite("a", "Margot", "ABC234", createdAtMillis = 0L)
        guestInvites.incoming.value = listOf(
            live,
            GameInvite("b", "Lucie", "XK7P9Q", createdAtMillis = -ttl - 1),
            // Pas encore datée par le serveur
            GameInvite("c", "Paul", "QQQQQQ", createdAtMillis = null),
        )
        val guest = lobby(Seat.GUEST, guestInvites)
        guest.onOpen()
        runCurrent()
        assertEquals(listOf(live), guest.ui.invites)
        // L'horloge avance : la liste se relit d'elle-même
        advanceTimeBy(ttl + TimeUnit.MINUTES.toMillis(1))
        runCurrent()
        assertTrue(guest.ui.invites.isEmpty())
    }

    @Test
    fun `annuler le salon retire les invitations envoyées`() = runTest(dispatcher) {
        val (host, _) = hostingWithInvite()
        assertEquals(setOf(GUEST_UID), hostInvites.sentTo.value)
        host.onCancel()
        runCurrent()
        assertTrue(hostInvites.sentTo.value.isEmpty())
        assertNull(host.ui.inviteNotice)
        assertTrue(host.ui.friends.none { it.sent })
    }

    @Test
    fun `lancer le match retire les invitations envoyées, sans annoncer de refus`() = runTest(dispatcher) {
        val (host, code) = hostingWithInvite()
        // L'invité arrive par le code : le salon se lance
        val guest = lobby(Seat.GUEST, null)
        guest.onCodeChange(code)
        guest.onJoin()
        runCurrent()
        assertTrue(host.ui.launch is LobbyLaunch.Start)
        assertTrue(hostInvites.sentTo.value.isEmpty())
        assertNull(host.ui.inviteNotice)
    }

    @Test
    fun `salon expiré, les invitations envoyées sont retirées`() = runTest(dispatcher) {
        val (host, _) = hostingWithInvite()
        advanceTimeBy(TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong()) + 1)
        runCurrent()
        assertEquals(LobbyStep.Home, host.ui.step)
        assertTrue(hostInvites.sentTo.value.isEmpty())
    }

    @Test
    fun `refus vu par l'hôte, le salon reste ouvert`() = runTest(dispatcher) {
        val (host, code) = hostingWithInvite()
        // Margot refuse : son appareil supprime l'invitation
        hostInvites.sentTo.value -= GUEST_UID
        runCurrent()
        assertEquals(InviteNotice.Declined("Margot"), host.ui.inviteNotice)
        assertEquals(LobbyStep.Hosting(code), host.ui.step)
        assertFalse(host.ui.friends.first { it.uid == GUEST_UID }.sent)
        // Elle peut être réinvitée, une fois la pause anti-spam passée
        advanceTimeBy(COOLDOWN_MS + 1)
        host.onInviteFriend(GUEST_UID)
        runCurrent()
        assertEquals(2, hostInvites.sent.size)
    }

    @Test
    fun `après un envoi, « Inviter » est désactivé le temps de la pause anti-spam`() = runTest(dispatcher) {
        val (host, _) = hostingWithInvite()
        assertTrue(host.ui.inviteCooldown)
        // Pendant la pause, une autre invitation n'est pas tentée (pas de « Patientez » affiché)
        host.onInviteFriend("autre")
        runCurrent()
        assertEquals(1, hostInvites.sent.size)
        advanceTimeBy(COOLDOWN_MS + 1)
        assertFalse(host.ui.inviteCooldown)
        host.onInviteFriend("autre")
        runCurrent()
        assertEquals(2, hostInvites.sent.size)
        assertEquals(InviteNotice.Sent("Lucie"), host.ui.inviteNotice)
    }

    @Test
    fun `écoute de l'invitation envoyée en échec, l'ami redevient invitable sans message de refus`() = runTest(dispatcher) {
        hostInvites.sentFailure = SocialError.NETWORK
        val (host, code) = hostingWithInvite()
        assertEquals(LobbyStep.Hosting(code), host.ui.step)
        assertFalse(host.ui.friends.first { it.uid == GUEST_UID }.sent)
        assertEquals(InviteNotice.Sent("Margot"), host.ui.inviteNotice)
    }

    @Test
    fun `l'invitation acceptée reste tant que l'hôte n'a pas lancé la partie`() = runTest(dispatcher) {
        // Salon de l'hôte ouvert sans son appareil : il ne révèle jamais son secret
        server.view(Seat.HOST).create(CODE, FakeMatchServer.NAME_A, ids(deckA), MatchSeed.commit(CODE, server.hostSecret))
        val invite = GameInvite(HOST_UID, FakeMatchServer.NAME_A, CODE, createdAtMillis = 0L)
        guestInvites.incoming.value = listOf(invite)
        val guest = lobby(Seat.GUEST, guestInvites)
        guest.onOpen()
        runCurrent()
        guest.onAcceptInvite(invite)
        runCurrent()
        assertTrue(guest.ui.step is LobbyStep.AwaitingHost)
        // Supprimée maintenant, l'hôte encore en attente y lirait un refus
        assertEquals(listOf(invite), guestInvites.incoming.value)
        // L'invité s'en va avant le début : l'invitation reste (l'hôte la retire en fermant son salon)
        guest.onCancel()
        runCurrent()
        assertEquals(LobbyStep.Home, guest.ui.step)
        assertEquals(listOf(invite), guestInvites.incoming.value)
    }

    @Test
    fun `les amis ne sont écoutés que pendant l'affichage du salon`() = runTest(dispatcher) {
        val host = lobby(Seat.HOST, hostInvites)
        host.onOpen()
        runCurrent()
        assertEquals(1, hostFriends.subscriptionCount.value)
        // Rouvrir sans fermer n'ouvre pas une seconde écoute
        host.onOpen()
        runCurrent()
        assertEquals(1, hostFriends.subscriptionCount.value)
        host.onLeave()
        runCurrent()
        assertEquals(0, hostFriends.subscriptionCount.value)
        host.onOpen()
        runCurrent()
        assertEquals(1, hostFriends.subscriptionCount.value)
        // Partie lancée : l'écran se ferme sans onLeave, l'écoute s'arrête quand même
        host.onHidden()
        runCurrent()
        assertEquals(0, hostFriends.subscriptionCount.value)
    }

    @Test
    fun `sans magasin d'invitations, aucune section`() = runTest(dispatcher) {
        val (host, _) = hosting(invites = null)
        assertTrue(host.ui.friends.isEmpty())
        assertTrue(host.ui.invites.isEmpty())
        host.onInviteFriend(GUEST_UID)
        runCurrent()
        assertNull(host.ui.inviteNotice)
        host.onCancel()
        runCurrent()
        assertEquals(OnlineLobbyUiState(access = LobbyAccess.READY), host.ui)
    }

    private companion object {
        const val SEED = 7
        const val HOST_UID = "hote"
        const val GUEST_UID = "margot"
        const val CODE = "ABC234"
        val COOLDOWN_MS = TimeUnit.SECONDS.toMillis(FriendCodeRules.INVITE_COOLDOWN_S.toLong())
    }
}
