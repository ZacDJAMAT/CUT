package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.CollectionOwnershipStore
import com.saturne.cut.domain.account.CredentialStateCleaner
import com.saturne.cut.domain.account.LocalAccountData
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.ReauthProof
import com.saturne.cut.domain.account.RemoteCollectionStore
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.UserPage
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.collection.CollectionMerge
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Fausses passerelles en mémoire pour tester l'orchestration de [SessionRepository] sans Firebase ni Room. */

internal class FakeAuth(private val password: String = "secret") : AuthGateway {
    val user = MutableStateFlow<AuthUser?>(null)
    var deleted = false

    /** Comptes Google connus, par jeton d'identité ; un jeton absent est refusé comme par Firebase. */
    val googleAccounts = mutableMapOf<String, AuthUser>()

    /** Ajoute un compte Google et renvoie le jeton qui l'ouvre. */
    fun googleToken(email: String, name: String?): String {
        val token = "jeton-$email"
        googleAccounts[token] = AuthUser("uid-$email", email, AuthMethod.GOOGLE, name)
        return token
    }
    override val currentUser: Flow<AuthUser?> = user
    override fun currentUserNow(): AuthUser? = user.value

    override suspend fun signIn(email: String, password: String): Result<AuthUser> =
        if (password == this.password) Result.success(AuthUser("uid-$email", email).also { user.value = it })
        else Result.failure(AccountException(AccountErrorKind.INVALID_CREDENTIALS))

    override suspend fun signUp(email: String, password: String) = signIn(email, password)
    override suspend fun sendPasswordReset(email: String) = Result.success(Unit)
    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> =
        googleAccounts[idToken]?.let { Result.success(it.also { account -> user.value = account }) }
            ?: Result.failure(AccountException(AccountErrorKind.INVALID_CREDENTIALS))

    override suspend fun reauthenticate(proof: ReauthProof): Result<Unit> = when (proof) {
        is ReauthProof.Password ->
            if (proof.password == password) Result.success(Unit)
            else Result.failure(AccountException(AccountErrorKind.INVALID_CREDENTIALS))
        is ReauthProof.GoogleToken -> when (googleAccounts[proof.idToken]?.uid) {
            null -> Result.failure(AccountException(AccountErrorKind.INVALID_CREDENTIALS))
            user.value?.uid -> Result.success(Unit)
            else -> Result.failure(AccountException(AccountErrorKind.WRONG_ACCOUNT))
        }
    }

    override suspend fun deleteCurrentUser(): Result<Unit> {
        deleted = true
        user.value = null
        return Result.success(Unit)
    }

    override fun signOut() {
        user.value = null
    }
}

internal class FakeProfiles : ProfileStore {
    val created = mutableMapOf<String, String>()
    val methods = mutableMapOf<String, AuthMethod>()

    /** Avancement du tutoriel enregistré par compte ; un compte présent ici a un profil lisible. */
    val tutorial = mutableMapOf<String, AccountTutorialProgress>()
    override fun observeProfile(uid: String): Flow<UserProfile?> = flowOf(
        tutorial[uid]?.let { UserProfile(uid, "Joe", "$uid@cut.fr", Role.PLAYER, null, null, tutorial = it) },
    )
    /** Serveur injoignable ou profil illisible : la lecture au rattachement échoue. */
    var serverReadFails = false
    override suspend fun fetchProfileFromServer(uid: String): Result<UserProfile?> =
        if (serverReadFails) Result.failure(AccountException(AccountErrorKind.PERMISSION_DENIED)) else Result.success(observeProfile(uid).first())
    override suspend fun updateTutorialProgress(uid: String, progress: AccountTutorialProgress): Result<Unit> {
        tutorial[uid] = progress
        return Result.success(Unit)
    }
    override suspend fun createProfileIfMissing(
        uid: String,
        email: String,
        displayName: String,
        authMethod: AuthMethod,
    ): Result<Unit> {
        if (created.putIfAbsent(uid, displayName) == null) methods[uid] = authMethod
        return Result.success(Unit)
    }
    override suspend fun updateDisplayName(uid: String, displayName: String) = Result.success(Unit)

    /** Variations de portefeuille reçues, dans l'ordre : (billets, statuettes) par compte. */
    val walletChanges = mutableListOf<Triple<String, Int, Int>>()
    var walletWriteFails = false
    override suspend fun adjustWallet(uid: String, billets: Int, statuettes: Int): Result<Unit> {
        if (walletWriteFails) return Result.failure(AccountException(AccountErrorKind.PERMISSION_DENIED))
        walletChanges += Triple(uid, billets, statuettes)
        return Result.success(Unit)
    }
    /** Écritures d'achat (sans attente du serveur) parmi [walletChanges], dans l'ordre. */
    val localWalletChanges = mutableListOf<Triple<String, Int, Int>>()
    override suspend fun adjustWalletLocally(uid: String, billets: Int, statuettes: Int): Result<Unit> =
        adjustWallet(uid, billets, statuettes).onSuccess { localWalletChanges += Triple(uid, billets, statuettes) }
    /** Ancres de recharge des packs reçues, dans l'ordre : (compte, ancre). */
    val packRefills = mutableListOf<Pair<String, Long>>()
    var packRefillWriteFails = false
    override suspend fun updatePackRefill(uid: String, anchorMs: Long): Result<Unit> {
        if (packRefillWriteFails) return Result.failure(AccountException(AccountErrorKind.PERMISSION_DENIED))
        packRefills += uid to anchorMs
        return Result.success(Unit)
    }
    val showcases = mutableMapOf<String, List<String>>()
    override suspend fun updateShowcase(uid: String, cardIds: List<String>): Result<Unit> {
        showcases[uid] = cardIds
        return Result.success(Unit)
    }
    override suspend fun setRole(uid: String, role: Role) = Result.success(Unit)
    override suspend fun listUsers(afterCursor: UserCursor?) = Result.success(UserPage(emptyList(), null))
    var deleteFails = false
    override suspend fun deleteProfile(uid: String): Result<Unit> {
        if (deleteFails) return Result.failure(AccountException(AccountErrorKind.NETWORK))
        created.remove(uid)
        return Result.success(Unit)
    }
}

internal class FakeRemote : RemoteCollectionStore {
    val cards = mutableMapOf<String, MutableList<RemoteCard>>()
    var offline = false

    /** Exécuté pendant la lecture réseau : simule ce qui arrive sur l'appareil pendant ce temps (pack ouvert…). */
    var duringFetch: () -> Unit = {}
    override suspend fun fetchAllCards(uid: String): Result<List<RemoteCard>> {
        duringFetch()
        return if (offline) Result.failure(AccountException(AccountErrorKind.NETWORK))
        else Result.success(cards[uid].orEmpty().toList())
    }
    override fun observeCardChanges(uid: String): Flow<List<RemoteCard>> = emptyFlow()
    override suspend fun pushCards(uid: String, sessionId: String, cards: List<OwnedCard>) = Result.success(Unit)
    override suspend fun deleteAllCards(uid: String): Result<Unit> {
        cards.remove(uid)
        return Result.success(Unit)
    }
}

internal class FakeLocal : LocalCollectionStore {
    val cards = MutableStateFlow<List<OwnedCard>>(emptyList())
    /** Même calcul que la transaction Room : lecture de l'état courant au moment de la fusion. */
    override suspend fun mergeGuestInto(remote: List<RemoteCard>, keepGuest: Boolean) {
        val guest = if (keepGuest) cards.value else emptyList()
        cards.value = CollectionMerge.mergeGuest(guest, remote)
    }
    override suspend fun resetLocalShares() {
        cards.value = cards.value.map { it.copy(localCount = 0, dirty = false) }
    }
    override suspend fun markAllUnsent() {
        cards.value = cards.value.map { it.copy(localCount = it.count, dirty = true) }
    }
    override suspend fun clear() {
        cards.value = emptyList()
    }
    override suspend fun applyRemote(changes: List<RemoteCard>, sessionId: String) {
        val byId = cards.value.associateBy { it.id }.toMutableMap()
        changes.forEach { remote ->
            CollectionMerge.applyRemote(byId[remote.id], remote, sessionId)?.let { byId[it.id] = it }
        }
        cards.value = byId.values.toList()
    }
    override suspend fun dirtyBatch(limit: Int) = cards.value.filter { it.dirty }.take(limit)
    override suspend fun markSent(sent: List<OwnedCard>) {
        val sentIds = sent.map { it.id }.toSet()
        cards.value = cards.value.map { if (it.id in sentIds) it.copy(dirty = false) else it }
    }
    override fun observeDirtyCount(): Flow<Int> = cards.map { list -> list.count { it.dirty } }
}

/** Decks et tutoriel de l'appareil : effacements comptés, avancement gardé comme les préférences (jamais à reculons). */
internal class FakeLocalData : LocalAccountData {
    var purges = 0
    var progress = AccountTutorialProgress.NONE
    var decks = 0
    override suspend fun purge() {
        purges++
        decks = 0
        progress = AccountTutorialProgress.NONE
    }
    override suspend fun adoptTutorialProgress(remote: AccountTutorialProgress) {
        progress = progress.max(remote)
    }
}

/** Compte les oublis du sélecteur de comptes Google. */
internal class FakeCredentialState : CredentialStateCleaner {
    var clears = 0
    override suspend fun clear() {
        clears++
    }
}

internal class FakeOwnership : CollectionOwnershipStore {
    var owner: String? = null
    var session: String? = null
    override suspend fun ownerUid() = owner
    override suspend fun sessionId() = session
    override suspend fun attach(uid: String, sessionId: String) {
        owner = uid
        session = sessionId
    }
    override suspend fun detach() {
        owner = null
        session = null
    }
}
