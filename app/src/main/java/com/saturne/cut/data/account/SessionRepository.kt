package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.CollectionOwnershipStore
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.RemoteCollectionStore
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.UserProfile
import java.util.UUID
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Issue d'une demande de déconnexion. */
sealed interface SignOutResult {
    data object Done : SignOutResult

    /** Des cartes n'ont pas pu être envoyées à temps : l'interface demande confirmation avant de forcer. */
    data class PendingCards(val count: Int) : SignOutResult
}

/**
 * Session de compte de l'appareil : qui est connecté, à qui appartient la collection locale,
 * et l'orchestration connexion / fusion / déconnexion / suppression.
 *
 * Un seul [Mutex] sérialise ces opérations et les changements d'authentification : une connexion
 * et la notification Firebase qui la suit ne fusionnent jamais deux fois la collection.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionRepository(
    private val accountsAvailable: Boolean,
    private val auth: AuthGateway,
    private val profiles: ProfileStore,
    private val remoteCollection: RemoteCollectionStore,
    private val localCollection: LocalCollectionStore,
    ownership: CollectionOwnershipStore,
    private val scope: CoroutineScope,
    newSessionId: () -> String = { UUID.randomUUID().toString() },
    private val flushTimeout: Duration = FLUSH_TIMEOUT,
) {
    private val mutex = Mutex()
    private val attachment = CollectionAttachment(remoteCollection, localCollection, ownership, newSessionId)
    private val _activeSession = MutableStateFlow<ActiveSession?>(null)

    /** Session dont le profil manquant a déjà été recréé : une seule tentative réussie par session. */
    @Volatile
    private var profileRepairedForSession: String? = null

    /** Session ouverte (collection rattachée au compte) : la synchronisation ne tourne que pendant celle-ci. */
    val activeSession: StateFlow<ActiveSession?> = _activeSession.asStateFlow()

    /** État de session à afficher : invité, compte connecté (avec son profil dès qu'il est lu) ou indisponible. */
    val state: StateFlow<SessionState> =
        if (!accountsAvailable) {
            MutableStateFlow(SessionState.Unavailable).asStateFlow()
        } else {
            auth.currentUser
                .flatMapLatest { user -> user?.let(::observeSignedIn) ?: flowOf(SessionState.Guest) }
                .stateIn(scope, SharingStarted.Eagerly, initialState())
        }

    /** Répare une base restaurée puis suit l'authentification (compte restauré au lancement, session révoquée). */
    fun start() {
        if (!accountsAvailable) return
        scope.launch {
            mutex.withLock { attachment.repairRestoredBackup() }
            auth.currentUser.collect { user -> mutex.withLock { onAuthChanged(user) } }
        }
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = mutex.withLock {
        val user = auth.signIn(email, password).getOrElse { return@withLock Result.failure(it) }
        attachOrSignOut(user)
    }

    /**
     * Crée le compte, son profil avec le pseudo choisi, puis y verse la collection invitée.
     * Tout se fait sous le verrou : la notification Firebase du nouveau compte ne peut pas créer
     * le profil avant nous avec le pseudo par défaut.
     */
    suspend fun signUp(email: String, password: String, displayName: String): Result<Unit> = mutex.withLock {
        if (DisplayNameRules.validate(displayName) != null) {
            return@withLock failure(AccountErrorKind.INVALID_DISPLAY_NAME)
        }
        if (_activeSession.value == null && attachment.holdsUnsavedCardsOfAnotherAccount(uid = null)) {
            return@withLock failure(AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED)
        }
        val user = auth.signUp(email, password).getOrElse { return@withLock Result.failure(it) }
        // Échec toléré : le profil sera recréé (pseudo par défaut) une fois la session ouverte
        profiles.createProfileIfMissing(user.uid, user.email, DisplayNameRules.clean(displayName))
        attachOrSignOut(user)
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = auth.sendPasswordReset(email)

    suspend fun updateDisplayName(displayName: String): Result<Unit> {
        if (DisplayNameRules.validate(displayName) != null) return failure(AccountErrorKind.INVALID_DISPLAY_NAME)
        val uid = auth.currentUserNow()?.uid ?: return failure(AccountErrorKind.INVALID_CREDENTIALS)
        return profiles.updateDisplayName(uid, DisplayNameRules.clean(displayName))
    }

    /** @param cardIds vitrine choisie ; null revient à la vitrine automatique */
    suspend fun updateShowcase(cardIds: List<String>?): Result<Unit> {
        val uid = auth.currentUserNow()?.uid ?: return failure(AccountErrorKind.INVALID_CREDENTIALS)
        return profiles.updateShowcase(uid, cardIds)
    }

    /**
     * Déconnexion : attend d'abord l'envoi des cartes en attente (au plus [flushTimeout]).
     * @param force déconnecte même si des cartes n'ont pas pu être envoyées (elles sont perdues)
     */
    suspend fun signOut(force: Boolean = false): SignOutResult = mutex.withLock {
        if (!force && _activeSession.value != null) {
            val flushed = withTimeoutOrNull(flushTimeout) { localCollection.observeDirtyCount().first { it == 0 } }
            if (flushed == null) return@withLock SignOutResult.PendingCards(localCollection.observeDirtyCount().first())
        }
        _activeSession.value = null
        auth.signOut()
        attachment.becomeGuest()
        SignOutResult.Done
    }

    /**
     * Supprime le compte et ses données, puis repasse l'appareil en invité, collection vide.
     * Le mot de passe est toujours redemandé : Firebase l'exige pour une session ancienne, et le vérifier
     * avant d'effacer quoi que ce soit évite un compte à moitié supprimé.
     */
    suspend fun deleteAccount(password: String): Result<Unit> = mutex.withLock {
        val user = auth.currentUserNow() ?: return@withLock failure(AccountErrorKind.INVALID_CREDENTIALS)
        auth.reauthenticate(password).getOrElse { return@withLock Result.failure(it) }
        // Synchronisation arrêtée : elle ne doit pas réécrire les cartes qu'on efface
        val session = _activeSession.value
        _activeSession.value = null
        var remoteCardsErased = false
        remoteCollection.deleteAllCards(user.uid)
            .onSuccess { remoteCardsErased = true }
            .mapCatching { profiles.deleteProfile(user.uid).getOrThrow() }
            .mapCatching { auth.deleteCurrentUser().getOrThrow() }
            .onSuccess { attachment.becomeGuest() }
            .onFailure {
                // Cartes déjà effacées du compte : toute la collection locale doit repartir à la reprise
                if (remoteCardsErased) localCollection.markAllUnsent()
                _activeSession.value = session
            }
    }

    // ---------------------------------------------------------------------------------------------

    private fun initialState(): SessionState =
        auth.currentUserNow()?.let { SessionState.SignedIn(it, profile = null) } ?: SessionState.Guest

    private fun observeSignedIn(user: AuthUser) = profiles.observeProfile(user.uid)
        // Profil absent alors que la session est ouverte (création échouée) : on le recrée
        .onEach { profile -> if (profile == null) scope.launch { repairProfile(user) } }
        .map<UserProfile?, SessionState> { SessionState.SignedIn(user, it) }
        .onStart { emit(SessionState.SignedIn(user, profile = null)) }
        // Profil illisible (droits, réseau) : on reste connecté, sans profil
        .catch { emit(SessionState.SignedIn(user, profile = null)) }

    /**
     * Changement d'authentification venu de Firebase (lancement, connexion, session révoquée). Appelé sous [mutex].
     * Une perte de session imprévue ne vide pas la collection : ses cartes non envoyées repartiront
     * si le même compte se reconnecte.
     */
    private suspend fun onAuthChanged(user: AuthUser?) {
        if (user == null) {
            _activeSession.value = null
            return
        }
        // Notification périmée (déconnecté depuis, par exemple après un rattachement refusé) : rien à faire
        if (auth.currentUserNow()?.uid != user.uid) return
        attachOrSignOut(user)
    }

    /**
     * Rattache la collection au compte et ouvre la session ; en cas d'échec, déconnecte pour ne jamais
     * afficher un compte connecté sans collection rattachée. Appelé sous [mutex].
     */
    private suspend fun attachOrSignOut(user: AuthUser): Result<Unit> {
        if (_activeSession.value?.uid == user.uid) return Result.success(Unit)
        val sessionId = attachment.attach(user.uid).getOrElse { error ->
            auth.signOut()
            return Result.failure(error)
        }
        _activeSession.value = ActiveSession(user.uid, sessionId)
        repairProfile(user)
        return Result.success(Unit)
    }

    /** Recrée le profil manquant avec un pseudo par défaut, au plus une fois par session (échec toléré). */
    private suspend fun repairProfile(user: AuthUser) {
        val session = _activeSession.value ?: return
        if (session.uid != user.uid || profileRepairedForSession == session.sessionId) return
        profiles.createProfileIfMissing(user.uid, user.email, DisplayNameRules.defaultFor(user.email))
            .onSuccess { profileRepairedForSession = session.sessionId }
    }

    private fun <T> failure(kind: AccountErrorKind): Result<T> = Result.failure(AccountException(kind))

    private companion object {
        /** Attente maximale de l'envoi des cartes avant de proposer une déconnexion forcée. */
        val FLUSH_TIMEOUT = 10.seconds
    }
}
