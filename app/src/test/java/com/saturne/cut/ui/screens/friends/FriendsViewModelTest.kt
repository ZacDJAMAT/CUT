package com.saturne.cut.ui.screens.friends

import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendStatus
import com.saturne.cut.domain.social.DuelRecord
import com.saturne.cut.domain.social.FakeFriendsStore
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.domain.social.SocialError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Écran Amis sur le faux magasin en mémoire : accès, envoi par code, erreurs, demandes croisées, actions et réessai. */
@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {
    private val store = FakeFriendsStore()
    private val alice = Friend("uid-alice", "Alice", sinceMillis = 1L)
    private val bob = FriendRequest("uid-bob", "moi", "Bob", createdAtMillis = 1L)

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    private fun opened(name: String? = "Moi", friends: FakeFriendsStore? = store): FriendsViewModel =
        FriendsViewModel(friends, { name }).also { it.onOpen() }

    private val FriendsViewModel.ui: FriendsUiState get() = uiState.value

    private fun FriendsViewModel.send(code: String) {
        onCodeChange(code)
        onSend()
    }

    private fun FriendsViewModel.errorOf(): SocialError? = (ui.notice as? FriendsNotice.Error)?.error

    @Test
    fun `sans Firebase, l'acces est NO_ACCOUNTS`() {
        assertEquals(FriendsAccess.NO_ACCOUNTS, opened(friends = null).ui.access)
    }

    @Test
    fun `sans compte connecte, l'acces est NOT_SIGNED_IN et rien n'est lu`() {
        val vm = opened(name = null)
        assertEquals(FriendsAccess.NOT_SIGNED_IN, vm.ui.access)
        assertTrue(store.calls.isEmpty())
    }

    @Test
    fun `connecte, le code et les listes sont charges`() {
        store.friends.value = listOf(alice)
        store.incoming.value = listOf(bob)
        val vm = opened()
        assertEquals(FriendsAccess.READY, vm.ui.access)
        assertEquals(FriendsCode.Ready("ABCD2345"), vm.ui.myCode)
        assertEquals(FriendsLists.READY, vm.ui.lists)
        assertEquals(listOf(alice), vm.ui.friends)
        assertEquals(listOf(bob), vm.ui.incoming)
    }

    @Test
    fun `la saisie est mise en majuscules, filtree et bornee`() {
        val vm = opened()
        vm.onCodeChange("ab-cd 23x45yz9")
        assertEquals("ABCD23X4", vm.ui.codeInput)
        assertTrue(vm.ui.codeComplete)
    }

    @Test
    fun `un code envoye ajoute une demande et vide la saisie`() {
        store.codes["K7M2P9QX"] = "uid-carl"
        val vm = opened()
        vm.send("k7m2p9qx")
        assertEquals(FriendsNotice.RequestSent, vm.ui.notice)
        assertEquals("", vm.ui.codeInput)
        assertTrue("sendRequest:uid-carl" in store.calls)
        assertEquals(listOf("uid-carl"), vm.ui.outgoing.map { it.toUid })
        assertFalse(vm.ui.sending)
    }

    @Test
    fun `son propre code est refuse sans rien ecrire`() {
        val vm = opened()
        vm.send("ABCD2345")
        assertEquals(SocialError.OWN_CODE, vm.errorOf())
        assertTrue(store.calls.none { it.startsWith("sendRequest") })
    }

    @Test
    fun `un code inconnu est refuse`() {
        val vm = opened()
        vm.send("ZZZZZZZZ")
        assertEquals(SocialError.CODE_UNKNOWN, vm.errorOf())
        assertTrue(store.calls.none { it.startsWith("sendRequest") })
    }

    @Test
    fun `un ami deja ajoute est refuse avant d'ecrire`() {
        store.friends.value = listOf(alice)
        store.codes["K7M2P9QX"] = alice.uid
        val vm = opened()
        vm.send("K7M2P9QX")
        assertEquals(SocialError.ALREADY_FRIENDS, vm.errorOf())
        assertTrue(store.calls.none { it.startsWith("sendRequest") })
    }

    @Test
    fun `un envoi trop rapproche affiche l'erreur du serveur`() {
        store.codes["K7M2P9QX"] = "uid-carl"
        val vm = opened()
        vm.onCodeChange("K7M2P9QX")
        store.failure = SocialError.TOO_SOON
        vm.onSend()
        assertEquals(SocialError.TOO_SOON, vm.errorOf())
        // La saisie reste, pour pouvoir renvoyer
        assertEquals("K7M2P9QX", vm.ui.codeInput)
        assertFalse(vm.ui.sending)
    }

    @Test
    fun `une demande croisee est acceptee au lieu d'etre envoyee`() {
        store.incoming.value = listOf(bob)
        store.codes["K7M2P9QX"] = bob.fromUid
        val vm = opened()
        vm.send("K7M2P9QX")
        assertTrue("accept:uid-bob" in store.calls)
        assertTrue(store.calls.none { it.startsWith("sendRequest") })
        assertEquals(FriendsNotice.Accepted("Bob"), vm.ui.notice)
        assertEquals(listOf("uid-bob"), vm.ui.friends.map { it.uid })
        assertTrue(vm.ui.incoming.isEmpty())
    }

    @Test
    fun `accepter une demande cree l'ami`() {
        store.incoming.value = listOf(bob)
        val vm = opened()
        vm.onAccept(bob)
        assertEquals(FriendsNotice.Accepted("Bob"), vm.ui.notice)
        assertEquals(listOf("Bob"), vm.ui.friends.map { it.name })
        assertTrue(vm.ui.pending.isEmpty())
    }

    @Test
    fun `refuser une demande la retire sans message`() {
        store.incoming.value = listOf(bob)
        val vm = opened()
        vm.onDecline(bob)
        assertTrue("decline:uid-bob" in store.calls)
        assertTrue(vm.ui.incoming.isEmpty())
        assertNull(vm.ui.notice)
    }

    @Test
    fun `annuler une demande envoyee la retire`() {
        store.outgoing.value = listOf(FriendRequest("moi", "uid-carl", "Moi", createdAtMillis = 1L))
        val vm = opened()
        vm.onCancel("uid-carl")
        assertTrue("cancel:uid-carl" in store.calls)
        assertTrue(vm.ui.outgoing.isEmpty())
    }

    @Test
    fun `retirer un ami demande une confirmation`() {
        store.friends.value = listOf(alice)
        val vm = opened()
        vm.onRemoveClick(alice)
        assertEquals(alice, vm.ui.confirmRemove)
        assertTrue(store.calls.none { it.startsWith("remove") })

        vm.onDismissRemove()
        assertNull(vm.ui.confirmRemove)
        assertTrue(store.calls.none { it.startsWith("remove") })

        vm.onRemoveClick(alice)
        vm.onConfirmRemove()
        assertNull(vm.ui.confirmRemove)
        assertTrue("remove:uid-alice" in store.calls)
        assertTrue(vm.ui.friends.isEmpty())
    }

    @Test
    fun `une erreur reseau propose de reessayer l'envoi`() {
        store.codes["K7M2P9QX"] = "uid-carl"
        val vm = opened()
        vm.onCodeChange("K7M2P9QX")
        store.failure = SocialError.NETWORK
        vm.onSend()
        assertEquals(SocialError.NETWORK, vm.errorOf())

        store.failure = null
        vm.onRetry()
        assertEquals(FriendsNotice.RequestSent, vm.ui.notice)
        assertEquals(listOf("uid-carl"), vm.ui.outgoing.map { it.toUid })
    }

    @Test
    fun `une erreur reseau sur une action se rejoue`() {
        store.friends.value = listOf(alice)
        val vm = opened()
        vm.onRemoveClick(alice)
        store.failure = SocialError.NETWORK
        vm.onConfirmRemove()
        assertEquals(SocialError.NETWORK, vm.errorOf())
        assertEquals(listOf(alice), vm.ui.friends)

        store.failure = null
        vm.onRetry()
        assertNull(vm.ui.notice)
        assertTrue(vm.ui.friends.isEmpty())
    }

    @Test
    fun `un envoi sans reponse s'arrete a la borne et se rejoue`() = runTest {
        store.codes["K7M2P9QX"] = "uid-carl"
        val vm = opened()
        vm.onCodeChange("K7M2P9QX")
        store.hanging = true
        vm.onSend()
        assertNull(vm.errorOf())
        advanceTimeBy(FriendsViewModel.NETWORK_TIMEOUT_MS + 1)
        assertEquals(SocialError.NETWORK, vm.errorOf())

        store.hanging = false
        vm.onRetry()
        assertEquals(FriendsNotice.RequestSent, vm.ui.notice)
    }

    @Test
    fun `une action sans reponse s'arrete a la borne et se rejoue`() = runTest {
        store.friends.value = listOf(alice)
        val vm = opened()
        vm.onRemoveClick(alice)
        store.hanging = true
        vm.onConfirmRemove()
        assertNull(vm.errorOf())
        advanceTimeBy(FriendsViewModel.NETWORK_TIMEOUT_MS + 1)
        assertEquals(SocialError.NETWORK, vm.errorOf())
        assertEquals(listOf(alice), vm.ui.friends)

        store.hanging = false
        vm.onRetry()
        assertTrue(vm.ui.friends.isEmpty())
    }

    @Test
    fun `un code ami illisible se relit`() {
        store.failure = SocialError.NETWORK
        val vm = opened()
        assertEquals(FriendsCode.Failed(SocialError.NETWORK), vm.ui.myCode)

        store.failure = null
        vm.onReload()
        assertEquals(FriendsCode.Ready("ABCD2345"), vm.ui.myCode)
    }

    @Test
    fun `a 100 amis, ni envoi ni acceptation`() {
        store.friends.value = List(FriendsViewModel.MAX_FRIENDS) { Friend("u$it", "Ami $it") }
        store.incoming.value = listOf(bob)
        store.codes["K7M2P9QX"] = "uid-carl"
        val vm = opened()
        vm.send("K7M2P9QX")
        assertEquals(FriendsNotice.LimitReached, vm.ui.notice)
        vm.onAccept(bob)
        assertEquals(FriendsNotice.LimitReached, vm.ui.notice)
        assertTrue(store.calls.none { it.startsWith("sendRequest") || it.startsWith("accept") })
    }

    @Test
    fun `rouvrir l'ecran repart d'un etat vierge`() {
        store.codes["K7M2P9QX"] = "uid-carl"
        val vm = opened()
        vm.send("K7M2P9QX")
        vm.onClose()
        vm.onOpen()
        assertEquals("", vm.ui.codeInput)
        assertNull(vm.ui.notice)
    }
    @Test
    fun `le statut des amis suit la presence et le bilan`() {
        store.friends.value = listOf(alice)
        store.presence.value = mapOf(alice.uid to System.currentTimeMillis())
        store.duels.value = mapOf(alice.uid to DuelRecord(wins = 2, losses = 1))
        val vm = opened()
        assertEquals(true, vm.ui.statusOf(alice.uid).online)
        assertEquals(DuelRecord(wins = 2, losses = 1), vm.ui.statusOf(alice.uid).record)
        assertEquals(FriendStatus(), vm.ui.statusOf("inconnu"))
    }

    @Test
    fun `deux ecrans ouverts partagent l'ecoute, qui s'arrete a la fermeture du dernier`() {
        store.friends.value = listOf(alice)
        val vm = opened()
        vm.onOpen()
        vm.onClose()
        // Le premier écran est encore ouvert : une liste mise à jour est toujours reçue
        store.friends.value = listOf(alice, Friend("uid-bob", "Bob"))
        assertEquals(2, vm.ui.friends.size)
        vm.onClose()
        store.friends.value = listOf(alice)
        assertEquals(2, vm.ui.friends.size)
    }
}
