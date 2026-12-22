package com.saturne.cut.ui.screens.online

import com.saturne.cut.domain.social.SocialError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.data.local.SavedMatchSlot
import com.saturne.cut.data.local.SavedOnlineMatch
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.online.ClapStakes
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.MatchSeed
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.GameInviteStore
import com.saturne.cut.domain.social.toSocialError
import com.saturne.cut.ui.screens.battle.online.DECK_A_ID
import com.saturne.cut.ui.screens.battle.online.DECK_B_ID
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSession
import com.saturne.cut.ui.screens.battle.online.OnlineBattleSetup
import com.saturne.cut.ui.screens.battle.online.agreedSeed
import com.saturne.cut.ui.screens.battle.online.prepareResume
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Salon du combat en ligne : créer un match et attendre l'invité, rejoindre par code, reprendre le match enregistré.
 * L'hôte tire son secret et publie son engagement à la création ; quand l'invité arrive, les deux decks sont vérifiés
 * avant le reveal (un deck refusé ferme le match sans vainqueur), puis la graine combinée lance la partie
 * ([OnlineLobbyUiState.launch], une seule fois). Le match est enregistré pour la reprise dès qu'il existe.
 *
 * [accountName] : pseudo du compte connecté, null sans compte. [myDeckIds] : ids du deck actif s'il est complet et
 * jouable, null sinon. [loadDeck] : reconstruction d'un deck publié (ids, id du deck, nom).
 *
 * Invitations entre amis ([invites], null sans Firebase : rien ne change alors) : l'invitation ne porte que le code du
 * salon, l'accepter passe par le même chemin que la saisie du code. [incomingInvites] : invitations reçues et vivantes,
 * écoutées une fois pour l'app (`GameInviteWatcher`) ; [friends] : amis du compte, écoutés tant que l'écran est ouvert ;
 * [myUid] : compte connecté ; [recordDuel] : écrit le bilan contre l'adversaire quand le match est fini (hors de ce ViewModel,
 * qui peut être vidé avant la fin du match).
 *
 * Mise (recherche d'adversaire seulement) : [billets] lit mon solde une fois le profil lu (null s'il ne l'est pas à
 * temps : erreur réseau) ; sous [ClapStakes.BASE], la recherche est refusée ([OnlineError.NOT_ENOUGH_BILLETS]). Mon
 * plafond ([ClapStakes.capFor]) est posé sur le salon public créé ou rejoint. [syncStake] : règle la mise d'un match hors
 * de ce ViewModel (pendant la partie, à la fin, après un abandon) ; [settleStakes] : rattrapage des mises, à l'ouverture
 * du salon. [background] : lance une tâche qui survit à ce ViewModel (fermeture d'un match quitté).
 */
class OnlineLobbyViewModel(
    private val store: OnlineMatchStore?,
    private val accountName: () -> String?,
    private val myDeckIds: suspend () -> List<String>?,
    private val loadDeck: suspend (cardIds: List<String>, deckId: String, name: String) -> NamedDeck?,
    private val saved: SavedMatchSlot,
    private val random: Random = Random.Default,
    private val newSecret: () -> String = { MatchSeed.newSecret() },
    private val now: () -> Long = System::currentTimeMillis,
    invites: GameInviteStore? = null,
    incomingInvites: Flow<List<GameInvite>> = emptyFlow(),
    private val friends: Flow<List<Friend>> = emptyFlow(),
    myUid: () -> String? = { null },
    private val recordDuel: (OnlineBattleSetup, MatchEnd) -> Unit = { _, _ -> },
    private val billets: suspend () -> Int? = { ClapStakes.MAX_STAKE },
    private val syncStake: (code: String) -> Unit = {},
    /** Règlement attendu (fermeture d'un match quitté) : vrai s'il a abouti. */
    private val syncStakeNow: suspend (code: String) -> Boolean = { true },
    private val settleStakes: () -> Unit = {},
    background: ((suspend () -> Unit) -> Unit)? = null,
) : ViewModel() {

    private val background: (suspend () -> Unit) -> Unit = background ?: { block -> viewModelScope.launch { block() } }

    // Un match enregistré non terminé est repris d'office par l'écran du salon (voir resumable) ; gagné aux points, il ne l'est pas
    private val _uiState = MutableStateFlow(OnlineLobbyUiState(resumable = saved.current?.takeIf { !it.wonOnScore }?.code))
    val uiState: StateFlow<OnlineLobbyUiState> = _uiState.asStateFlow()

    /** Création, arrivée, attente ou reprise en cours. */
    private var job: Job? = null

    /** Match du salon, créé ou rejoint mais pas encore lancé : à fermer si le salon est annulé. */
    private var lobbyMatch: SavedOnlineMatch? = null

    private val invitations = invites?.let { LobbyInvitations(it, myUid, NETWORK_TIMEOUT_MS) }

    /** Invitations envoyées par l'hôte ; l'état reste celui de ce ViewModel. */
    private val hostInvites = invitations?.let { invitations ->
        LobbyHostInvites(viewModelScope, invitations, { _uiState.value }, { change -> _uiState.update(change) }, NETWORK_TIMEOUT_MS)
    }

    /** Écoute des amis, ouverte à [onOpen] et fermée à [onLeave]. */
    private var friendsJob: Job? = null

    init {
        // Flux déjà partagé par l'app : s'y abonner n'ouvre aucune nouvelle écoute réseau
        if (invitations != null) {
            viewModelScope.launch { incomingInvites.collect { live -> _uiState.update { it.copy(invites = live) } } }
        }
    }

    /** Le salon s'affiche : droits relus, amis écoutés. Sans effet sur les droits pendant une création, une attente ou une reprise. */
    fun onOpen() {
        watchFriends()
        // Mises de matchs finis ou expirés pendant que le salon était fermé
        settleStakes()
        if (_uiState.value.step != LobbyStep.Home || job?.isActive == true) return
        _uiState.update { it.copy(resumable = resumableNow()?.code) }
        job = viewModelScope.launch {
            val access = accessNow()
            _uiState.update { it.copy(access = access) }
        }
    }

    /** Saisie du code : majuscules, lettres et chiffres seulement, longueur bornée. */
    fun onCodeChange(input: String) {
        val code = input.filter { it.isLetterOrDigit() }.uppercase().take(OnlineProtocol.CODE_LENGTH)
        _uiState.update { it.copy(codeInput = code, error = null) }
    }

    fun onCreateLobby() = start(LobbyStep.Creating) { store -> host(store) }

    /** Ami à inviter dès que le salon qu'on crée pour lui est en attente (« Défier »). */
    private var challenge: String? = null

    /**
     * « Défier » l'ami [uid] : crée un salon et l'y invite tout de suite ; sans effet si le salon ne peut pas être créé
     * maintenant. Ami déjà en partie : un message, ni salon ni invitation. [onStart] : appelé quand le salon se crée.
     */
    fun onChallenge(uid: String, onStart: () -> Unit = {}) {
        val state = _uiState.value
        if (state.access != LobbyAccess.READY || state.step != LobbyStep.Home || job?.isActive == true || resumableNow() != null) return
        val store = store ?: return
        job = viewModelScope.launch {
            if (invitations?.isBusy(uid) == true) {
                _uiState.update { it.copy(inviteNotice = InviteNotice.Failed(SocialError.FRIEND_BUSY)) }
                return@launch
            }
            challenge = uid
            _uiState.update { it.copy(step = LobbyStep.Creating, error = null) }
            onStart()
            host(store)
        }
    }

    /**
     * Recherche d'adversaire (« Jouer » en ligne) : un salon public en attente est rejoint ; sinon le sien est ouvert et attend,
     * en regardant régulièrement si un autre est apparu. Deux joueurs qui cherchent en même temps s'entendent sans serveur :
     * celui dont le code est le plus grand ferme son salon et rejoint l'autre.
     */
    fun onFindMatch() {
        val store = store ?: return
        if (_uiState.value.step != LobbyStep.Home || resumableNow() != null) return
        // L'écran qui s'ouvre vérifie encore les droits (onOpen) : la recherche attend la fin de cette vérification
        val checking = job
        _uiState.update { it.copy(step = LobbyStep.Searching, error = null, playerName = accountName(), searchOpponent = null) }
        job = viewModelScope.launch {
            checking?.join()
            search(store)
        }
    }

    fun onJoin() {
        val code = OnlineProtocol.normalizeCode(_uiState.value.codeInput) ?: return
        start(LobbyStep.Joining) { store -> join(store, code) }
    }

    /**
     * Reprend le match enregistré, sans choix pour le joueur : le salon l'appelle dès qu'il peut (compte connecté, deck
     * prêt). Sans effet s'il n'y a rien à reprendre ou si une étape est déjà en cours.
     */
    fun onResumeMatch() {
        val match = resumableNow() ?: return
        start(LobbyStep.Resuming) { store -> resume(store, match) }
    }

    /** Annuler le salon en cours (création, attente de l'invité ou de l'hôte) : le match, pas encore commencé, se ferme sans vainqueur. */
    fun onCancel() {
        job?.cancel()
        job = null
        challenge = null
        lobbyMatch?.let(::closeMatch)
        lobbyMatch = null
        // Match lancé que l'écran n'a jamais ouvert : abandonné, pour que l'adversaire ne joue pas contre personne
        if (_uiState.value.launch != null) saved.current?.let(::closeMatch)
        endInvites()
        _uiState.update { it.copy(step = LobbyStep.Home, launch = null, resumable = resumableNow()?.code, hostName = null, hostingExpiresAtMillis = null, playerName = null, searchOpponent = null) }
    }

    /** Quitter l'écran du salon : comme [onCancel], sans message affiché au retour ; l'écoute des amis s'arrête. */
    fun onLeave() {
        onCancel()
        onHidden()
        _uiState.update { it.copy(error = null, codeInput = "") }
    }

    /** Le salon n'est plus affiché (retour, ou partie lancée) : l'écoute des amis s'arrête, [onOpen] la rouvre. */
    fun onHidden() {
        friendsJob?.cancel()
        friendsJob = null
    }

    fun onDismissError() = _uiState.update { it.copy(error = null) }

    /** Le hub a lancé le match annoncé par [OnlineLobbyUiState.launch]. */
    fun onLaunchHandled() = _uiState.update { it.copy(launch = null, step = LobbyStep.Home, codeInput = "", hostName = null, hostingExpiresAtMillis = null, playerName = null, searchOpponent = null) }

    /** Le match lancé est fini (ou quitté) pour de bon : plus rien à reprendre. */
    fun onMatchClosed() {
        saved.current = null
        _uiState.update { it.copy(resumable = null) }
    }

    // --- Invitations -------------------------------------------------------------------------

    /** Hôte : invite l'ami [uid] dans le salon en attente ; son refus (invitation retirée) sera signalé. */
    fun onInviteFriend(uid: String) {
        hostInvites?.invite(uid, accountName())
    }

    /**
     * Invité : rejoint le salon de l'invitation par le chemin de la saisie du code, puis retire l'invitation qui a servi,
     * une fois la partie commencée (après le reveal) : plus tôt, l'hôte encore en attente y lirait un refus.
     */
    fun onAcceptInvite(invite: GameInvite) {
        val invitations = invitations ?: return
        val store = store ?: return
        // Acceptée depuis le toast, n'importe où : un salon ouvert ou une recherche en cours sont quittés d'abord
        if (_uiState.value.step != LobbyStep.Home) onCancel()
        // Un match non terminé se reprend avant tout autre (le salon s'ouvre et le reprend)
        if (resumableNow() != null) return
        // Une vérification des droits encore en cours (onOpen) est attendue, comme pour la recherche
        val checking = job
        _uiState.update { it.copy(step = LobbyStep.Joining, error = null) }
        job = viewModelScope.launch {
            checking?.join()
            join(store, invite.code)
        }
        viewModelScope.launch {
            val after = _uiState.first { it.step != LobbyStep.Joining && it.step !is LobbyStep.AwaitingHost }
            // Gardée après une annulation, un deck pas prêt ou une erreur réseau : elle peut encore servir (l'hôte la
            // retire en fermant son salon, sinon son TTL)
            val spent = after.step != LobbyStep.Home ||
                (after.error != null && after.error != LobbyError.Online(OnlineError.NETWORK))
            if (spent) invitations.remove(invite)
        }
    }

    /** Invité : refuse l'invitation (retirée ; l'hôte le voit). */
    fun onDeclineInvite(invite: GameInvite) {
        val invitations = invitations ?: return
        viewModelScope.launch {
            invitations.remove(invite).exceptionOrNull()?.let { error ->
                _uiState.update { it.copy(inviteNotice = InviteNotice.Failed(error.toSocialError())) }
            }
        }
    }

    fun onDismissInviteNotice() = _uiState.update { it.copy(inviteNotice = null) }

    /** Amis du compte, écoutés tant que l'écran est ouvert ; une écoute arrêtée (fermeture, échec) reprend à l'ouverture. */
    private fun watchFriends() {
        val hostInvites = hostInvites ?: return
        if (friendsJob?.isActive == true) return
        friendsJob = viewModelScope.launch { friends.catch { emit(emptyList()) }.collect(hostInvites::onFriends) }
    }

    /** Le salon se ferme : invitations envoyées retirées ([LobbyHostInvites.end]) et message d'invitation effacé. */
    private fun endInvites() {
        hostInvites?.end()
        _uiState.update { it.copy(inviteNotice = null) }
    }

    // --- Déroulés ----------------------------------------------------------------------------

    private fun start(step: LobbyStep, block: suspend (OnlineMatchStore) -> Unit) {
        val store = store ?: return
        if (job?.isActive == true) return
        // Un match non terminé se reprend avant tout autre : seule la reprise passe ici
        if (resumableNow() != null && step != LobbyStep.Resuming) return
        _uiState.update { it.copy(step = step, error = null) }
        job = viewModelScope.launch { block(store) }
    }

    /** Hôte : un code libre (un code déjà pris est tiré de nouveau, sans rien montrer), puis l'attente de l'invité. */
    private suspend fun host(store: OnlineMatchStore) {
        val name = accountName() ?: return denied(LobbyAccess.NOT_SIGNED_IN)
        val deck = myDeckIds() ?: return denied(LobbyAccess.DECK_NOT_READY)
        val secret = newSecret()
        repeat(MAX_CODE_ATTEMPTS) {
            val code = OnlineProtocol.newCode(random)
            val created = bounded { store.create(code, name, deck, MatchSeed.commit(code, secret)) }
            val error = created.exceptionOrNull()?.let(::errorOf)
            if (error == null) {
                val match = SavedOnlineMatch(code, Seat.HOST, secret)
                keep(match)
                awaitGuest(store, match, deadline = now() + LOBBY_TTL_MS)
                return
            }
            if (error != OnlineError.CODE_TAKEN) return fail(error)
        }
        fail(OnlineError.CODE_TAKEN)
    }

    /**
     * Hôte : attend l'invité jusqu'à [deadline] (horloge de l'appareil) ; passé ce délai, le salon se ferme sans
     * vainqueur ([OnlineError.EXPIRED]).
     */
    private suspend fun awaitGuest(store: OnlineMatchStore, match: SavedOnlineMatch, deadline: Long) {
        _uiState.update { it.copy(step = LobbyStep.Hosting(match.code), hostName = accountName(), hostingExpiresAtMillis = deadline) }
        challenge?.let { friend ->
            challenge = null
            hostInvites?.invite(friend, accountName())
        }
        val seen = watchUntil(store, match.code, deadline - now()) { it == null || it.status != MatchStatus.WAITING }
            ?: return fail(OnlineError.NETWORK)
        val info = when (seen) {
            Seen.Late -> return close(match, OnlineError.EXPIRED)
            is Seen.Match -> seen.info
        }
        when (info?.status) {
            MatchStatus.JOINED -> startAsHost(store, match, info)
            MatchStatus.PLAYING -> {
                // Déjà commencé (reveal fait par une reprise précédente) : la partie se relit
                lobbyMatch = null
                resume(store, match)
            }
            MatchStatus.WAITING, MatchStatus.FINISHED, null -> closed()
        }
    }

    /** Recherche d'adversaire : voir [onFindMatch]. Bornée à [OnlineProtocol.MATCHMAKING_TIMEOUT_S]. */
    private suspend fun search(store: OnlineMatchStore) {
        val name = accountName() ?: return denied(LobbyAccess.NOT_SIGNED_IN)
        val deck = myDeckIds() ?: return denied(LobbyAccess.DECK_NOT_READY)
        // La recherche engage la mise de base : sans elle, personne n'est cherché
        val balance = billets() ?: return fail(OnlineError.NETWORK)
        val cap = ClapStakes.capFor(balance) ?: return fail(OnlineError.NOT_ENOUGH_BILLETS)
        val deadline = now() + MATCHMAKING_TIMEOUT_MS
        var own: SavedOnlineMatch? = null
        // Salons dont la jointure a échoué (pris, expiré, autre version) : pas réessayés pendant cette recherche
        val refused = mutableSetOf<String>()
        while (now() < deadline) {
            // Mon salon ouvert : seuls les salons de code plus petit comptent, le plus petit attend
            val mine = own
            val lobbies = bounded { store.openLobbies() }.getOrElse { return fail(errorOf(it)) }
            val target = lobbies.firstOrNull { it.code !in refused && (mine == null || it.code < mine.code) }
            if (target != null) {
                mine?.let { closeMatch(it) }
                lobbyMatch = null
                own = null
                val joined = bounded { store.join(target.code, name, deck, newSecret(), cap) }
                val info = joined.getOrElse { error ->
                    if (errorOf(error) == OnlineError.NETWORK) return fail(OnlineError.NETWORK)
                    refused += target.code
                    null
                } ?: continue
                val match = SavedOnlineMatch(target.code, Seat.GUEST, hostSecret = null, public = true)
                keep(match)
                showOpponent(info.hostName)
                return awaitHost(store, match, info)
            }
            if (own == null) {
                own = openPublicLobby(store, name, deck, cap) ?: return
                _uiState.update { it.copy(step = LobbyStep.Searching) }
            }
            val waiting = own
            val seen = watchUntil(store, waiting.code, MATCHMAKING_POLL_MS.coerceAtMost(deadline - now())) { it == null || it.status != MatchStatus.WAITING }
                ?: return fail(OnlineError.NETWORK)
            if (seen is Seen.Match) {
                return when (seen.info?.status) {
                    MatchStatus.JOINED -> { showOpponent(seen.info.guestName); startAsHost(store, waiting, seen.info) }
                    MatchStatus.PLAYING -> { lobbyMatch = null; resume(store, waiting) }
                    else -> closed()
                }
            }
        }
        own?.let { close(it, null) }
        toHome(LobbyError.NoOpponent)
    }

    /** L'adversaire est trouvé : son arrivée s'affiche un instant avant la suite (le « Versus » vient juste après). */
    private suspend fun showOpponent(name: String?) {
        _uiState.update { it.copy(searchOpponent = name ?: "?") }
        delay(OPPONENT_FOUND_MS)
    }

    /** Mon salon public pour la recherche (un code déjà pris est tiré de nouveau) ; null si la création a échoué (l'erreur est affichée). */
    private suspend fun openPublicLobby(store: OnlineMatchStore, name: String, deck: List<String>, cap: Int): SavedOnlineMatch? {
        val secret = newSecret()
        repeat(MAX_CODE_ATTEMPTS) {
            val code = OnlineProtocol.newCode(random)
            val created = bounded { store.create(code, name, deck, MatchSeed.commit(code, secret), public = true, cap = cap) }
            val error = created.exceptionOrNull()?.let(::errorOf)
            if (error == null) return SavedOnlineMatch(code, Seat.HOST, secret, public = true).also(::keep)
            if (error != OnlineError.CODE_TAKEN) { fail(error); return null }
        }
        fail(OnlineError.CODE_TAKEN)
        return null
    }

    /** Hôte : les deux decks sont vérifiés avant le reveal ; un refus ferme le match, qui n'a pas commencé. */
    private suspend fun startAsHost(store: OnlineMatchStore, match: SavedOnlineMatch, info: MatchInfo) {
        _uiState.update { it.copy(step = LobbyStep.Starting) }
        val secret = match.hostSecret ?: return close(match, null)
        val revealed = info.copy(hostSecret = secret, status = MatchStatus.PLAYING)
        val setup = setupOf(revealed, Seat.HOST) ?: return close(match, OnlineError.INVALID_DECK)
        bounded { store.reveal(match.code, secret) }.exceptionOrNull()?.let { return fail(errorOf(it)) }
        launch(LobbyLaunch.Start(setup, newSession(store, setup.code), afterSearch = _uiState.value.searchOpponent != null))
    }

    /** Invité : prend la place libre, vérifie le deck de l'hôte, puis attend que l'hôte révèle son secret. */
    private suspend fun join(store: OnlineMatchStore, code: String) {
        val name = accountName() ?: return denied(LobbyAccess.NOT_SIGNED_IN)
        val deck = myDeckIds() ?: return denied(LobbyAccess.DECK_NOT_READY)
        // Un salon public rejoint par son code est misé comme les autres : mon plafond l'accompagne
        // Salon entre amis : pas de mise, le profil n'a pas à être lu ; profil pas encore lu sur un salon misé : refusé
        // par le magasin faute de plafond
        val cap = billets()?.let(ClapStakes::capFor)
        val info = bounded { store.join(code, name, deck, newSecret(), cap) }.getOrElse { return fail(errorOf(it)) }
        val match = SavedOnlineMatch(code, Seat.GUEST, hostSecret = null, public = info.public)
        keep(match)
        awaitHost(store, match, info)
    }

    /**
     * Invité : le deck de l'hôte est vérifié tout de suite (avant le reveal, un refus ferme le match sans vainqueur), puis
     * le reveal est attendu au plus [HOST_REVEAL_MS] : au-delà, l'hôte est muet et le match se ferme.
     */
    private suspend fun awaitHost(store: OnlineMatchStore, match: SavedOnlineMatch, info: MatchInfo) {
        _uiState.update { it.copy(step = LobbyStep.AwaitingHost(match.code, info.hostName)) }
        loadDeck(info.hostDeck, DECK_A_ID, info.hostName) ?: return close(match, OnlineError.INVALID_DECK)
        // La première lecture peut venir du cache, d'avant mon arrivée (salon encore « en attente », lu par la recherche) :
        // seuls la partie lancée ou le match fini comptent
        val seen = watchUntil(store, match.code, HOST_REVEAL_MS) { it == null || it.status == MatchStatus.PLAYING || it.status == MatchStatus.FINISHED }
            ?: return fail(OnlineError.NETWORK)
        val playing = when (seen) {
            Seen.Late -> return close(match, OnlineError.HOST_SILENT)
            is Seen.Match -> seen.info?.takeIf { it.status == MatchStatus.PLAYING } ?: return closed()
        }
        _uiState.update { it.copy(step = LobbyStep.Starting) }
        // Engagement de l'hôte non tenu ou règles différentes : la partie ne peut pas se jouer à l'identique
        if (playing.agreedSeed() == null) return close(match, OnlineError.VERSION_MISMATCH)
        val setup = setupOf(playing, Seat.GUEST) ?: return close(match, OnlineError.INVALID_DECK)
        launch(LobbyLaunch.Start(setup, newSession(store, setup.code), afterSearch = _uiState.value.searchOpponent != null))
    }

    /** Reprise : selon l'état du match, retour à l'attente du salon, ou relecture de la partie ([prepareResume]). */
    private suspend fun resume(store: OnlineMatchStore, match: SavedOnlineMatch) {
        _uiState.update { it.copy(step = LobbyStep.Resuming) }
        val info = bounded { readOnce(store, match.code) }.getOrElse { return fail(errorOf(it)) }
        // Avant le reveal, le match reste celui du salon : une annulation le ferme sans vainqueur
        if (info?.status == MatchStatus.WAITING || info?.status == MatchStatus.JOINED) lobbyMatch = match
        when {
            info == null || info.status == MatchStatus.FINISHED -> closed()
            // Partie jamais finie (perdant disparu) : les mises sont rendues, rien à reprendre
            info.status == MatchStatus.PLAYING && info.expiresAtMillis?.let { now() > it } == true -> {
                syncStake(match.code)
                closed()
            }
            info.status == MatchStatus.WAITING && match.seat == Seat.HOST && match.hostSecret != null ->
                awaitGuest(store, match, deadline = (info.createdAtMillis ?: now()) + LOBBY_TTL_MS)
            info.status == MatchStatus.WAITING -> close(match, null)
            info.status == MatchStatus.JOINED && match.seat == Seat.GUEST -> awaitHost(store, match, info)
            info.status == MatchStatus.JOINED -> startAsHost(store, match, info)
            else -> {
                prepareResume(store, match, loadDeck).fold(
                    onSuccess = { launch(LobbyLaunch.Resume(it, newSession(store, match.code))) },
                    onFailure = { error ->
                        val online = errorOf(error)
                        // Partie impossible à rejouer ici : quittée, pour ne pas laisser l'adversaire attendre
                        if (online != OnlineError.NETWORK) closeMatch(match)
                        fail(online)
                    },
                )
            }
        }
    }

    // --- Outils ------------------------------------------------------------------------------

    private suspend fun accessNow(): LobbyAccess = when {
        store == null -> LobbyAccess.NO_ACCOUNTS
        accountName() == null -> LobbyAccess.NOT_SIGNED_IN
        myDeckIds() == null -> LobbyAccess.DECK_NOT_READY
        else -> LobbyAccess.READY
    }

    /** Decks des deux camps reconstruits et graine commune ; null si un deck est refusé ou si la graine ne se vérifie pas. */
    private suspend fun setupOf(info: MatchInfo, seat: Seat): OnlineBattleSetup? {
        val guestName = info.guestName ?: return null
        val guestDeck = info.guestDeck ?: return null
        val seed = info.agreedSeed() ?: return null
        val deckA = loadDeck(info.hostDeck, DECK_A_ID, info.hostName) ?: return null
        val deckB = loadDeck(guestDeck, DECK_B_ID, guestName) ?: return null
        return OnlineBattleSetup(info.code, seat, seed, deckA, deckB, info.hostName, guestName, info.uidOf(seat.opponent), info.stake,
            // La mise n'est payée qu'au lancement de la partie : le solde lu ici est celui d'avant
            startBalance = if (info.stake != null) billets() else null)
    }

    private fun newSession(store: OnlineMatchStore, code: String) = OnlineBattleSession(
        store,
        // La fin d'un ancien match n'oublie pas celui enregistré depuis
        onClosed = { if (saved.current?.code == code) onMatchClosed() },
        onFinished = recordDuel,
        onStakeChange = syncStake,
        // Gagné aux points : le match enregistré ne s'abandonne plus, et son gain reste suivi pour le rattrapage
        onWonOnScore = {
            saved.addPendingWin(code)
            saved.current?.takeIf { it.code == code }?.let { saved.current = it.copy(wonOnScore = true) }
        },
    )

    /** Le match existe : enregistré pour la reprise, et à fermer si le salon est annulé. */
    private fun keep(match: SavedOnlineMatch) {
        saved.current = match
        lobbyMatch = match
    }

    private fun launch(launch: LobbyLaunch) {
        lobbyMatch = null
        endInvites()
        _uiState.update { it.copy(launch = launch, resumable = null) }
    }

    /** Ferme le match [match] (au mieux, sans attendre) et l'oublie ; [error] : le message à montrer, null pour aucun. */
    private fun close(match: SavedOnlineMatch, error: OnlineError?) {
        closeMatch(match)
        lobbyMatch = null
        toHome(error?.let(LobbyError::Online))
    }

    /** Le match a été fermé par l'autre joueur, ou n'existe plus : rien à reprendre. */
    private fun closed() {
        saved.current = null
        lobbyMatch = null
        toHome(LobbyError.MatchClosed)
    }

    /**
     * Abandon écrit au mieux, borné, hors de la tâche en cours et de ce ViewModel ([background] : quitter l'écran ne
     * l'arrête pas) : avant le reveal, le match se termine sans vainqueur. Le match n'est plus proposé tout de suite, mais
     * reste enregistré jusqu'au règlement de sa mise : en échec, le rattrapage le retrouve. S'il reste ouvert, son TTL le
     * ferme.
     */
    private fun closeMatch(match: SavedOnlineMatch) {
        closing += match.code
        val store = store ?: return forget(match.code)
        background {
            withTimeoutOrNull(NETWORK_TIMEOUT_MS) { store.abandon(match.code) }
            // Match misé quitté en cours de partie : la mise perdue se règle (sans effet pour un match sans mise)
            if (syncStakeNow(match.code)) forget(match.code)
        }
    }

    /** Matchs quittés dont le règlement est en cours : plus proposés à la reprise. */
    private val closing = mutableSetOf<String>()

    /**
     * Le match à reprendre d'office : celui enregistré, sauf s'il est en train d'être quitté, ou gagné aux points (il est fini
     * pour moi : son gain se règle par le rattrapage, sans me renvoyer dans la partie).
     */
    private fun resumableNow(): SavedOnlineMatch? = saved.current?.takeIf { it.code !in closing && !it.wonOnScore }

    /** Oublie le match [code] s'il est encore celui enregistré. */
    private fun forget(code: String) {
        if (saved.current?.code == code) saved.current = null
    }

    private fun fail(error: OnlineError) {
        lobbyMatch = null
        toHome(LobbyError.Online(error))
    }

    private fun denied(access: LobbyAccess) = _uiState.update { it.copy(access = access, step = LobbyStep.Home) }

    private fun toHome(error: LobbyError?) {
        challenge = null
        endInvites()
        _uiState.update { it.copy(step = LobbyStep.Home, error = error, resumable = resumableNow()?.code, hostName = null, hostingExpiresAtMillis = null, playerName = null, searchOpponent = null) }
    }

    companion object {
        /** Codes tirés au plus pour un salon avant d'abandonner (un code pris est rarissime : 32^6 codes). */
        private const val MAX_CODE_ATTEMPTS = 5
        private val MATCHMAKING_TIMEOUT_MS = TimeUnit.SECONDS.toMillis(OnlineProtocol.MATCHMAKING_TIMEOUT_S.toLong())
        private val MATCHMAKING_POLL_MS = TimeUnit.SECONDS.toMillis(OnlineProtocol.MATCHMAKING_POLL_S.toLong())
        /** Temps laissé à l'écran de recherche pour montrer l'adversaire trouvé. */
        private const val OPPONENT_FOUND_MS = 1300L
        private val LOBBY_TTL_MS = TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong())

        /**
         * Attente du reveal par l'invité, en millisecondes : l'hôte vérifie les decks puis écrit son secret (une écriture
         * bornée à [OnlineProtocol.NETWORK_TIMEOUT_S]) ; le double laisse passer une écriture lente.
         */
        internal val HOST_REVEAL_MS = 2 * NETWORK_TIMEOUT_MS
    }
}
