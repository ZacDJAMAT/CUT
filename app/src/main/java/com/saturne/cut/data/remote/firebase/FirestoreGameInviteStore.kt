package com.saturne.cut.data.remote.firebase

import com.saturne.cut.domain.social.PresenceRules
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.GameInviteStore
import com.saturne.cut.domain.social.InviteRules
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.SocialException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * Invitations à un combat en ligne dans Firestore (`gameInvites/{from}_{to}`, un document par ami invité : réinviter
 * le même ami réécrit le même document). Chaque écriture est celle qu'acceptent `firestore.rules`. [currentUid] :
 * compte connecté, lu à chaque appel.
 */
class FirestoreGameInviteStore(
    private val firestore: FirebaseFirestore,
    private val currentUid: () -> String?,
    private val now: () -> Long = System::currentTimeMillis,
) : GameInviteStore {

    private fun invites() = firestore.collection(GAME_INVITES_COLLECTION)
    private fun inviteDoc(from: String, to: String) = invites().document(pairId(from, to))
    private fun friendDoc(uid: String, friendUid: String) =
        firestore.collection(USERS_COLLECTION).document(uid).collection(FRIENDS_COLLECTION).document(friendUid)
    private fun limitsDoc(uid: String) =
        firestore.collection(USERS_COLLECTION).document(uid).collection(SOCIAL_COLLECTION).document(SOCIAL_LIMITS_DOC)

    override suspend fun send(toUid: String, code: String, myName: String): Result<Unit> = socialCall(denied = SocialError.LOBBY_CLOSED) {
        val me = requireUid()
        // Amis des deux côtés, lus sur le serveur : les règles refuseraient aussi, mais sans dire pourquoi
        if (toUid.isEmpty() || toUid == me ||
            !friendDoc(me, toUid).get(Source.SERVER).await().exists() || !friendDoc(toUid, me).get(Source.SERVER).await().exists()
        ) {
            throw SocialException(SocialError.NOT_FRIENDS)
        }
        if (isBusy(toUid)) throw SocialException(SocialError.FRIEND_BUSY)
        val invite = mapOf(
            SocialFields.FROM to me,
            SocialFields.TO to toUid,
            SocialFields.FROM_NAME to myName,
            SocialFields.CODE to code,
            SocialFields.CREATED_AT to FieldValue.serverTimestamp(),
            SocialFields.EXPIRES_AT to expiresAt(),
        )
        val batch = firestore.batch()
        batch.set(limitsDoc(me), mapOf(SocialFields.LAST_INVITE_AT to FieldValue.serverTimestamp()), SetOptions.merge())
        batch.set(inviteDoc(me, toUid), invite)
        try {
            batch.commit().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                firestore.isTooSoon(me, SocialFields.LAST_INVITE_AT, FriendCodeRules.INVITE_COOLDOWN_S, now())
            ) {
                throw SocialException(SocialError.TOO_SOON, e)
            }
            throw e
        }
    }

    override suspend fun isBusy(uid: String): Boolean = socialCall {
        val data = firestore.collection(PRESENCE_COLLECTION).document(uid).get(Source.SERVER).await().data
        decodeBusy(data) && decodePresence(data)?.let { PresenceRules.isOnline(it, now()) } == true
    }.getOrDefault(false)

    override fun observeIncoming(): Flow<List<GameInvite>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        return invites().whereEqualTo(SocialFields.TO, uid).observeDecoded { decodeInvite(it.id, it.data) }
    }

    override fun observeSent(toUid: String): Flow<Boolean> {
        val uid = currentUid() ?: return flowOf(false)
        return callbackFlow {
            val registration = inviteDoc(uid, toUid).addSnapshotListener { snapshot: DocumentSnapshot?, error ->
                if (error != null) close(SocialException(error.toSocialError(SocialError.NETWORK), error))
                else trySend(snapshot?.let { decodeInvite(it.id, it.data) }?.let { InviteRules.isLive(it, now()) } ?: false)
            }
            awaitClose { registration.remove() }
        }
    }

    override suspend fun delete(fromUid: String, toUid: String): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        requireUid()
        val document = inviteDoc(fromUid, toUid)
        // Les règles refusent la suppression d'un document absent : lecture d'abord
        if (document.get(Source.SERVER).await().exists()) document.delete().await()
    }

    private fun requireUid(): String = currentUid() ?: throw SocialException(SocialError.NOT_SIGNED_IN)

    /** Échéance de conservation de l'invitation (TTL) : horloge de l'appareil, les règles tolèrent 1 heure. */
    private fun expiresAt(): Timestamp =
        Timestamp(Date(now() + TimeUnit.MINUTES.toMillis(FriendCodeRules.INVITE_RETENTION_MIN.toLong())))
}
