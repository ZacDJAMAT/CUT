package com.saturne.cut.domain.social

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Faux stores en mémoire des amis et invitations, réutilisables par les tests des écrans. Les flux se pilotent
 * directement (friends, incoming, ...) ; [failure] fait échouer tous les appels suivants avec l'erreur donnée.
 */
internal class FakeFriendsStore(var uid: String = "moi", var code: String = "ABCD2345") : FriendsStore {
    val friends = MutableStateFlow<List<Friend>>(emptyList())
    val incoming = MutableStateFlow<List<FriendRequest>>(emptyList())
    val outgoing = MutableStateFlow<List<FriendRequest>>(emptyList())

    /** Codes amis connus : code -> compte. */
    val codes = mutableMapOf<String, String>()

    /** Appels reçus, dans l'ordre : `sendRequest:uid`, `accept:uid`, `decline:uid`, `cancel:uid`, `remove:uid`. */
    val calls = mutableListOf<String>()
    val erased = mutableListOf<String>()
    var failure: SocialError? = null
    var eraseFailure: SocialError? = null

    /** Vrai : les appels suivants ne répondent jamais (réseau coupé, seule une borne de temps les arrête). */
    var hanging = false

    private suspend fun <T> run(call: String, block: () -> T): Result<T> {
        calls += call
        if (hanging) awaitCancellation()
        return failure?.let { Result.failure(SocialException(it)) } ?: Result.success(block())
    }

    override suspend fun myCode(): Result<String> = run("myCode") { code }

    override suspend fun findByCode(code: String): Result<String?> = run("findByCode:$code") { codes[code] }

    override fun observeFriends(): Flow<List<Friend>> = friends

    override fun observeIncoming(): Flow<List<FriendRequest>> = incoming.map { list -> list.filter { !it.declined } }

    // Comme le vrai magasin : une demande envoyée puis refusée reste listée (le refus est silencieux)
    override fun observeOutgoing(): Flow<List<FriendRequest>> = outgoing

    override suspend fun sendRequest(toUid: String, myName: String): Result<Unit> = run("sendRequest:$toUid") {
        outgoing.value += FriendRequest(uid, toUid, myName, createdAtMillis = 1L)
    }

    override suspend fun accept(request: FriendRequest): Result<Unit> = run("accept:${request.fromUid}") {
        incoming.value -= request
        friends.value += Friend(request.fromUid, request.fromName, sinceMillis = 1L)
    }

    override suspend fun decline(request: FriendRequest): Result<Unit> = run("decline:${request.fromUid}") {
        incoming.value -= request
    }

    override suspend fun cancel(toUid: String): Result<Unit> = run("cancel:$toUid") {
        outgoing.value = outgoing.value.filterNot { it.toUid == toUid }
    }

    override suspend fun remove(friendUid: String): Result<Unit> = run("remove:$friendUid") {
        friends.value = friends.value.filterNot { it.uid == friendUid }
    }

    /** Derniers signaux de présence des amis (millisecondes) ; touchés et effacés par l'appareil : `touchPresence`, `clearPresence`. */
    val presence = MutableStateFlow<Map<String, Long>>(emptyMap())
    val duels = MutableStateFlow<Map<String, DuelRecord>>(emptyMap())

    override fun observePresence(friendUids: Collection<String>): Flow<Map<String, Long>> =
        presence.map { seen -> seen.filterKeys { it in friendUids } }

    override suspend fun touchPresence(busy: Boolean): Result<Unit> = run("touchPresence") { }

    override suspend fun clearPresence(): Result<Unit> = run("clearPresence") { }

    override fun observeDuels(): Flow<Map<String, DuelRecord>> = duels

    override suspend fun recordDuel(friendUid: String, matchCode: String, outcome: DuelOutcome): Result<Unit> =
        run("recordDuel:$friendUid:$matchCode:$outcome") {
            duels.value += friendUid to ((duels.value[friendUid] ?: DuelRecord()) + outcome)
        }

    override suspend fun eraseAll(uid: String): Result<Unit> {
        erased += uid
        return eraseFailure?.let { Result.failure(SocialException(it)) } ?: Result.success(Unit)
    }

    /** Comptes dont la seconde étape (après le profil) a été demandée ; [afterProfileCheck] voit l'état à cet instant. */
    val erasedAfterProfile = mutableListOf<String>()
    var afterProfileCheck: (String) -> Unit = {}
    var afterProfileFailure: SocialError? = null

    override suspend fun eraseAfterProfile(uid: String): Result<Unit> {
        afterProfileCheck(uid)
        erasedAfterProfile += uid
        return afterProfileFailure?.let { Result.failure(SocialException(it)) } ?: Result.success(Unit)
    }
}

internal class FakeGameInviteStore(var uid: String = "moi") : GameInviteStore {
    /** Amis en partie. */
    val busy = mutableSetOf<String>()
    override suspend fun isBusy(uid: String): Boolean = uid in busy

    val incoming = MutableStateFlow<List<GameInvite>>(emptyList())

    /** Amis ayant une invitation vivante de ma part. */
    val sentTo = MutableStateFlow<Set<String>>(emptySet())
    val sent = mutableListOf<Triple<String, String, String>>()
    var failure: SocialError? = null

    /** Fait échouer l'écoute des invitations envoyées ([observeSent]) avec l'erreur donnée. */
    var sentFailure: SocialError? = null

    override suspend fun send(toUid: String, code: String, myName: String): Result<Unit> {
        sent += Triple(toUid, code, myName)
        failure?.let { return Result.failure(SocialException(it)) }
        sentTo.value += toUid
        return Result.success(Unit)
    }

    override fun observeIncoming(): Flow<List<GameInvite>> = incoming

    override fun observeSent(toUid: String): Flow<Boolean> = sentTo.map { sent ->
        sentFailure?.let { throw SocialException(it) }
        toUid in sent
    }

    override suspend fun delete(fromUid: String, toUid: String): Result<Unit> {
        failure?.let { return Result.failure(SocialException(it)) }
        if (fromUid == uid) sentTo.value -= toUid
        incoming.value = incoming.value.filterNot { it.fromUid == fromUid && uid == toUid }
        return Result.success(Unit)
    }
}
