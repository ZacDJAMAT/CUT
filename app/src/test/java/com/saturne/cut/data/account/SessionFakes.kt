package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.CollectionOwnershipStore
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.account.ProfileStore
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** Fausses passerelles en mémoire pour tester l'orchestration de [SessionRepository] sans Firebase ni Room. */

internal class FakeAuth(private val password: String = "secret") : AuthGateway {
    val user = MutableStateFlow<AuthUser?>(null)
    var deleted = false
    override val currentUser: Flow<AuthUser?> = user
    override fun currentUserNow(): AuthUser? = user.value

    override suspend fun signIn(email: String, password: String): Result<AuthUser> =
        if (password == this.password) Result.success(AuthUser("uid-$email", email).also { user.value = it })
        else Result.failure(AccountException(AccountErrorKind.INVALID_CREDENTIALS))

    override suspend fun signUp(email: String, password: String) = signIn(email, password)
    override suspend fun sendPasswordReset(email: String) = Result.success(Unit)
    override suspend fun reauthenticate(password: String): Result<Unit> =
        if (password == this.password) Result.success(Unit)
        else Result.failure(AccountException(AccountErrorKind.INVALID_CREDENTIALS))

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
    override fun observeProfile(uid: String): Flow<UserProfile?> = flowOf(null)
    override suspend fun createProfileIfMissing(uid: String, email: String, displayName: String): Result<Unit> {
        created.putIfAbsent(uid, displayName)
        return Result.success(Unit)
    }
    override suspend fun updateDisplayName(uid: String, displayName: String) = Result.success(Unit)
    override suspend fun updateShowcase(uid: String, cardIds: List<String>?) = Result.success(Unit)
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
