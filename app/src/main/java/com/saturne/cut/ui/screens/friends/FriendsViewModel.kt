package com.saturne.cut.ui.screens.friends

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.domain.social.FriendsStore
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.SocialException
import com.saturne.cut.domain.social.observeFriendStatus
import com.saturne.cut.domain.social.toSocialError
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * Écran Amis : code ami, ajout par code, demandes reçues et envoyées, liste d'amis.
 * On ajoute un ami uniquement par son code ; un refus est silencieux (l'expéditeur voit toujours « En attente »).
 *
 * [store] : null sans Firebase. [accountName] : pseudo du compte connecté, null sans compte ; il part avec la demande.
 * L'écran appelle [onOpen] à son ouverture et [onClose] à sa fermeture : les écoutes ne tournent que pendant l'affichage,
 * et un autre compte retrouve un écran vierge.
 */
class FriendsViewModel(
    private val store: FriendsStore?,
    private val accountName: () -> String?,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FriendsUiState())
    val uiState: StateFlow<FriendsUiState> = _uiState.asStateFlow()

    /** Écoute du code et des listes. */
    private var observing: Job? = null

    /** Dernière action qui a échoué faute de réseau, rejouée par [onRetry]. */
    private var retry: (() -> Unit)? = null

    /**
     * Écrans ouverts sur ce ViewModel (le hub « Jouer avec un ami » et la page Amis le partagent) : les écoutes s'arrêtent
     * à la fermeture du dernier, et un nouvel écran ouvert pendant qu'un autre l'est ne repart pas d'un écran vierge.
     */
    private var openCount = 0

    /** Compte pour lequel l'écran a été ouvert la dernière fois. */
    private var lastOpenedFor: String? = null

    fun onOpen() {
        openCount++
        if (openCount > 1) return
        val access = when {
            store == null -> FriendsAccess.NO_ACCOUNTS
            accountName() == null -> FriendsAccess.NOT_SIGNED_IN
            else -> FriendsAccess.READY
        }
        retry = null
        val name = accountName()
        // Même compte qu'à la dernière ouverture : les listes déjà lues restent affichées pendant la relecture. Sinon, la page Bataille
        // montrait « Chargement des amis… » à chaque retour d'une partie, un clignotement. Un autre compte retrouve un écran vierge.
        val sameAccount = name != null && name == lastOpenedFor && _uiState.value.access == access
        val kept = _uiState.value
        _uiState.value = if (sameAccount) FriendsUiState(
            access = access, myCode = kept.myCode, lists = kept.lists, friends = kept.friends, incoming = kept.incoming,
            outgoing = kept.outgoing, status = kept.status,
        ) else FriendsUiState(access = access)
        lastOpenedFor = name
        if (access == FriendsAccess.READY) observe()
    }

    fun onClose() {
        openCount = (openCount - 1).coerceAtLeast(0)
        if (openCount > 0) return
        observing?.cancel()
        observing = null
    }

    /** Relit le code et les listes (après un échec de lecture). */
    fun onReload() {
        _uiState.update { it.copy(myCode = FriendsCode.Loading, lists = FriendsLists.LOADING) }
        observe()
    }

    /** Saisie du code : majuscules, lettres et chiffres ASCII seulement (pas de « é » ni de chiffres d'autres écritures), longueur bornée. */
    fun onCodeChange(input: String) {
        val code = input.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' }.uppercase().take(FriendCodeRules.LENGTH)
        _uiState.update { it.copy(codeInput = code, notice = null) }
    }

    /**
     * Envoie une demande au propriétaire du code saisi. Rien n'est écrit pour son propre code, un ami déjà ajouté, une
     * demande déjà envoyée ou la limite d'amis ; si ce joueur nous a déjà écrit, sa demande est acceptée à la place.
     */
    fun onSend() {
        val store = store ?: return
        val state = _uiState.value
        if (state.access != FriendsAccess.READY || state.sending) return
        val code = FriendCodeRules.normalize(state.codeInput) ?: return fail(SocialError.CODE_UNKNOWN)
        val name = accountName() ?: return fail(SocialError.NOT_SIGNED_IN)
        _uiState.update { it.copy(sending = true, notice = null) }
        viewModelScope.launch {
            try {
                send(store, code, name)
            } finally {
                _uiState.update { it.copy(sending = false) }
            }
        }
    }

    fun onAccept(request: FriendRequest) {
        if (_uiState.value.friends.size >= MAX_FRIENDS) return notify(FriendsNotice.LimitReached)
        act(request.fromUid, { onAccept(request) }, FriendsNotice.Accepted(request.fromName)) { it.accept(request) }
    }

    fun onDecline(request: FriendRequest) {
        act(request.fromUid, { onDecline(request) }) { it.decline(request) }
    }

    fun onCancel(toUid: String) {
        act(toUid, { onCancel(toUid) }, FriendsNotice.RequestCancelled) { it.cancel(toUid) }
    }

    fun onRemoveClick(friend: Friend) = _uiState.update { it.copy(confirmRemove = friend, notice = null) }

    fun onDismissRemove() = _uiState.update { it.copy(confirmRemove = null) }

    fun onConfirmRemove() {
        val friend = _uiState.value.confirmRemove ?: return
        _uiState.update { it.copy(confirmRemove = null) }
        remove(friend)
    }

    fun onDismissNotice() {
        retry = null
        _uiState.update { it.copy(notice = null) }
    }

    /** Rejoue l'action qui a échoué faute de réseau. */
    fun onRetry() {
        val again = retry
        onDismissNotice()
        again?.invoke()
    }

    // --- Outils ------------------------------------------------------------------------------

    private fun remove(friend: Friend) {
        act(friend.uid, { remove(friend) }) { it.remove(friend.uid) }
    }

    private fun observe() {
        val store = store ?: return
        observing?.cancel()
        observing = viewModelScope.launch {
            launch { loadCode(store) }
            // Présence et bilan : sans eux (réseau, règles), la liste reste montrée, hors ligne et sans duel
            launch { store.observeFriendStatus().catch { emit(emptyMap()) }.collect { status -> _uiState.update { it.copy(status = status) } } }
            combine(store.observeFriends(), store.observeIncoming(), store.observeOutgoing()) { friends, incoming, outgoing ->
                Triple(friends, incoming, outgoing)
            }
                .catch { _uiState.update { it.copy(lists = FriendsLists.FAILED) } }
                .collect { (friends, incoming, outgoing) ->
                    _uiState.update {
                        it.copy(friends = friends, incoming = incoming, outgoing = outgoing, lists = FriendsLists.READY)
                    }
                }
        }
    }

    private suspend fun loadCode(store: FriendsStore) {
        val code = store.myCode().fold(
            onSuccess = { FriendsCode.Ready(it) },
            onFailure = { FriendsCode.Failed(it.toSocialError()) },
        )
        _uiState.update { it.copy(myCode = code) }
    }

    private suspend fun send(store: FriendsStore, code: String, name: String) {
        if (code == (_uiState.value.myCode as? FriendsCode.Ready)?.code) return fail(SocialError.OWN_CODE)
        val uid = bounded { store.findByCode(code) }.getOrElse { return fail(it.toSocialError(), ::onSend) }
            ?: return fail(SocialError.CODE_UNKNOWN)
        val state = _uiState.value
        if (state.friends.any { it.uid == uid }) return fail(SocialError.ALREADY_FRIENDS)
        state.incoming.firstOrNull { it.fromUid == uid }?.let { request ->
            _uiState.update { it.copy(codeInput = "") }
            return onAccept(request)
        }
        if (state.outgoing.any { it.toUid == uid }) return fail(SocialError.ALREADY_SENT)
        if (state.friends.size >= MAX_FRIENDS) return notify(FriendsNotice.LimitReached)
        bounded { store.sendRequest(uid, name) }.fold(
            onSuccess = {
                _uiState.update { it.copy(codeInput = "") }
                notify(FriendsNotice.RequestSent)
            },
            onFailure = { fail(it.toSocialError(), ::onSend) },
        )
    }

    /** Une action sur le compte [key], une à la fois par compte ; [success] est annoncé quand elle réussit. */
    private fun act(key: String, again: () -> Unit, success: FriendsNotice? = null, call: suspend (FriendsStore) -> Result<Unit>) {
        val store = store ?: return
        if (key in _uiState.value.pending) return
        _uiState.update { it.copy(pending = it.pending + key, notice = null) }
        viewModelScope.launch {
            val result = try {
                bounded { call(store) }
            } finally {
                _uiState.update { it.copy(pending = it.pending - key) }
            }
            result.fold(
                onSuccess = { success?.let(::notify) },
                onFailure = { fail(it.toSocialError(), again) },
            )
        }
    }

    private fun notify(notice: FriendsNotice) {
        retry = null
        _uiState.update { it.copy(notice = notice) }
    }

    /** Échec annoncé ; seul un échec réseau propose de [again] réessayer. */
    private fun fail(error: SocialError, again: (() -> Unit)? = null) {
        retry = again.takeIf { error == SocialError.NETWORK }
        _uiState.update { it.copy(notice = FriendsNotice.Error(error)) }
    }

    /**
     * Un appel réseau borné à [NETWORK_TIMEOUT_MS] : au-delà, [SocialError.NETWORK] (et « Réessayer »), au lieu d'une
     * attente sans fin hors ligne. Comme pour le salon, la borne n'annule que l'attente : une écriture déjà en file part au
     * retour du réseau, et les listes écoutées montrent alors son effet.
     */
    private suspend fun <T> bounded(call: suspend () -> Result<T>): Result<T> =
        withTimeoutOrNull(NETWORK_TIMEOUT_MS) { call() } ?: Result.failure(SocialException(SocialError.NETWORK))

    companion object {
        /**
         * Amis au plus. Limite côté client seulement (l'écran n'envoie ni n'accepte au-delà) : les règles ne comptent pas
         * les amis, un client modifié peut la dépasser.
         */
        const val MAX_FRIENDS = 100

        /** Borne d'un appel réseau, en millisecondes : celle du jeu en ligne. */
        internal val NETWORK_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(OnlineProtocol.NETWORK_TIMEOUT_S.toLong())

        /** Écran Amis de l'app : magasin des amis et pseudo du compte connecté. */
        fun create(context: Context): FriendsViewModel {
            val container = context.applicationContext.appContainer
            return FriendsViewModel(
                store = container.friends,
                accountName = { (container.sessionRepository.state.value as? SessionState.SignedIn)?.shownDisplayName },
            )
        }
    }
}
