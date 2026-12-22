package com.saturne.cut.data.remote.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.saturne.cut.domain.social.DuelOutcome
import com.saturne.cut.domain.social.DuelRecord
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.domain.social.FriendsStore
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.SocialException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * Amis dans Firestore : fiches `users/{uid}/friends/{fid}` (une par côté), demandes `friendRequests/{from}_{to}`, codes
 * `friendCodes/{code}`. Chaque écriture est celle qu'acceptent `firestore.rules` (compteur anti-spam, acceptation et
 * code dans le même batch) et ne réussit qu'une fois confirmée par le serveur. [currentUid] : compte connecté, lu à
 * chaque appel.
 */
class FirestoreFriendsStore(
    private val firestore: FirebaseFirestore,
    private val currentUid: () -> String?,
    private val now: () -> Long = System::currentTimeMillis,
) : FriendsStore {
    private val codes = FirestoreFriendCodes(firestore)

    private fun userDoc(uid: String) = firestore.collection(USERS_COLLECTION).document(uid)
    private fun friendsOf(uid: String): CollectionReference = userDoc(uid).collection(FRIENDS_COLLECTION)
    private fun friendDoc(uid: String, friendUid: String) = friendsOf(uid).document(friendUid)
    private fun presenceDoc(uid: String) = firestore.collection(PRESENCE_COLLECTION).document(uid)
    private fun duelsOf(uid: String): CollectionReference = userDoc(uid).collection(DUELS_COLLECTION)
    private fun limitsDoc(uid: String) = userDoc(uid).collection(SOCIAL_COLLECTION).document(SOCIAL_LIMITS_DOC)
    private fun requestDoc(from: String, to: String) = firestore.collection(FRIEND_REQUESTS_COLLECTION).document(pairId(from, to))
    private fun inviteDoc(from: String, to: String) = firestore.collection(GAME_INVITES_COLLECTION).document(pairId(from, to))

    override suspend fun myCode(): Result<String> = socialCall { codes.myCode(requireUid()) }

    override suspend fun findByCode(code: String): Result<String?> = socialCall {
        requireUid()
        if (FriendCodeRules.normalize(code) != code) return@socialCall null
        decodeCodeOwner(firestore.collection(FRIEND_CODES_COLLECTION).document(code).get().await().data)
    }

    override fun observeFriends(): Flow<List<Friend>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        return friendsOf(uid).observeDecoded { decodeFriend(it.id, it.data) }
            .map { friends -> friends.sortedBy { it.name.lowercase() } }
    }

    override fun observeIncoming(): Flow<List<FriendRequest>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        return firestore.collection(FRIEND_REQUESTS_COLLECTION).whereEqualTo(SocialFields.TO, uid)
            .observeDecoded { decodeRequest(it.id, it.data)?.takeIf { request -> !request.declined } }
    }

    override fun observeOutgoing(): Flow<List<FriendRequest>> {
        val uid = currentUid() ?: return flowOf(emptyList())
        // Refus silencieux : une demande refusée reste listée chez l'expéditeur, que l'écran montre « En attente »
        return firestore.collection(FRIEND_REQUESTS_COLLECTION).whereEqualTo(SocialFields.FROM, uid)
            .observeDecoded { decodeRequest(it.id, it.data) }
    }

    override suspend fun sendRequest(toUid: String, myName: String): Result<Unit> = socialCall(denied = SocialError.CODE_UNKNOWN) {
        val me = requireUid()
        if (toUid == me) throw SocialException(SocialError.OWN_CODE)
        if (toUid.isEmpty()) throw SocialException(SocialError.CODE_UNKNOWN)
        // Lectures du serveur : un cache périmé ne doit ni cacher une amitié ni laisser renvoyer une demande refusée
        if (friendDoc(me, toUid).get(Source.SERVER).await().exists()) throw SocialException(SocialError.ALREADY_FRIENDS)
        // Une demande refusée dont l'échéance est passée se remplace (pas de politique TTL pour la supprimer)
        val existing = requestDoc(me, toUid).get(Source.SERVER).await()
        if (existing.exists() && !existing.refusalExpired()) throw SocialException(SocialError.ALREADY_SENT)
        val request = mapOf(
            SocialFields.FROM to me,
            SocialFields.TO to toUid,
            SocialFields.FROM_NAME to myName,
            SocialFields.STATUS to STATUS_PENDING,
            SocialFields.CREATED_AT to FieldValue.serverTimestamp(),
            SocialFields.EXPIRES_AT to expiresAt(),
        )
        val batch = firestore.batch()
        batch.set(limitsDoc(me), mapOf(SocialFields.LAST_REQUEST_AT to FieldValue.serverTimestamp()), SetOptions.merge())
        batch.set(requestDoc(me, toUid), request)
        try {
            batch.commit().await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                firestore.isTooSoon(me, SocialFields.LAST_REQUEST_AT, FriendCodeRules.REQUEST_COOLDOWN_S, now())
            ) {
                throw SocialException(SocialError.TOO_SOON, e)
            }
            // Horloge de l'appareil en avance sur l'échéance : le refus bloque encore le renvoi
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && existing.exists()) {
                throw SocialException(SocialError.ALREADY_SENT, e)
            }
            throw e
        }
    }

    override suspend fun accept(request: FriendRequest): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        val me = requireUid()
        if (request.toUid != me) throw SocialException(SocialError.DENIED)
        // Les règles exigent mon pseudo actuel dans la fiche de l'ami : lu sur mon profil
        val myName = validSocialName(userDoc(me).get().await().data?.get(SocialFields.DISPLAY_NAME))
            ?: throw SocialException(SocialError.DENIED)
        val batch = firestore.batch()
        batch.set(friendDoc(me, request.fromUid), friendFields(request.fromName))
        batch.set(friendDoc(request.fromUid, me), friendFields(myName))
        batch.delete(requestDoc(request.fromUid, me))
        // Demande inverse devenue inutile : absente, sa suppression est sans effet
        batch.delete(requestDoc(me, request.fromUid))
        batch.commit().await()
    }

    override suspend fun decline(request: FriendRequest): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        val me = requireUid()
        if (request.toUid != me) throw SocialException(SocialError.DENIED)
        requestDoc(request.fromUid, me).update(SocialFields.STATUS, STATUS_DECLINED).await()
    }

    /**
     * Annule une demande envoyée. Refusée, elle n'est pas supprimée (les règles l'interdisent, le refus bloque le
     * renvoi) mais retirée : elle disparaît de la liste comme une demande annulée, sans trahir le refus.
     */
    override suspend fun cancel(toUid: String): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        val doc = requestDoc(requireUid(), toUid)
        val current = doc.get(Source.SERVER).await()
        when {
            !current.exists() || current.getString(SocialFields.STATUS) == STATUS_WITHDRAWN -> Unit
            current.getString(SocialFields.STATUS) == STATUS_DECLINED && !current.refusalExpired() ->
                doc.update(SocialFields.STATUS, STATUS_WITHDRAWN).await()
            else -> doc.delete().await()
        }
    }

    override fun observePresence(friendUids: Collection<String>): Flow<Map<String, Long>> {
        if (friendUids.isEmpty()) return flowOf(emptyMap())
        val seen = friendUids.distinct().map { uid -> lastSeenOf(uid).map { uid to it } }
        return combine(seen) { pairs -> pairs.mapNotNull { (uid, at) -> at?.let { uid to it } }.toMap() }
    }

    /** Signal d'un ami, au fil de ses changements ; une lecture refusée (ami retiré entre-temps) vaut « aucun signal ». */
    private fun lastSeenOf(uid: String): Flow<Long?> = callbackFlow {
        val registration = presenceDoc(uid).addSnapshotListener { snapshot, error ->
            trySend(if (error != null) null else decodePresence(snapshot?.data))
        }
        awaitClose { registration.remove() }
    }

    override suspend fun touchPresence(busy: Boolean): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        // « busy » écrit seulement en partie : hors partie, le signal reste celui des versions précédentes
        val signal = mapOf(SocialFields.AT to FieldValue.serverTimestamp()) + if (busy) mapOf(SocialFields.BUSY to true) else emptyMap()
        presenceDoc(requireUid()).set(signal).await()
    }

    override suspend fun clearPresence(): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        presenceDoc(requireUid()).delete().await()
    }

    override fun observeDuels(): Flow<Map<String, DuelRecord>> {
        val uid = currentUid() ?: return flowOf(emptyMap())
        return duelsOf(uid).observeDecoded { doc -> decodeDuel(doc.data)?.let { doc.id to it } }.map { it.toMap() }
    }

    override suspend fun recordDuel(friendUid: String, matchCode: String, outcome: DuelOutcome): Result<Unit> =
        socialCall(denied = SocialError.DENIED) {
            val doc = duelsOf(requireUid()).document(friendUid)
            firestore.runTransaction { transaction ->
                val current = transaction.get(doc)
                if (current.getString(SocialFields.LAST_MATCH) == matchCode) return@runTransaction
                val record = (decodeDuel(current.data) ?: DuelRecord()) + outcome
                transaction.set(
                    doc,
                    mapOf(
                        SocialFields.WINS to record.wins, SocialFields.LOSSES to record.losses, SocialFields.DRAWS to record.draws,
                        SocialFields.LAST_MATCH to matchCode, SocialFields.UPDATED_AT to FieldValue.serverTimestamp(),
                    ),
                )
            }.await()
        }

    override suspend fun remove(friendUid: String): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        val me = requireUid()
        val batch = firestore.batch()
        batch.delete(friendDoc(me, friendUid))
        batch.delete(friendDoc(friendUid, me))
        batch.commit().await()
    }

    /**
     * Efface tout ce que les règles laissent au compte [uid] : les deux fiches de chaque amitié et les invitations
     * échangées avec chaque ami, les demandes reçues, les demandes envoyées en attente, les invitations reçues et
     * envoyées (y compris à un ancien ami), le code ami. Le compteur anti-spam part après le profil
     * ([eraseAfterProfile]). Ne peuvent pas disparaître (refusé par les règles) : les demandes envoyées puis refusées
     * dont l'échéance `expiresAt` n'est pas passée.
     */
    override suspend fun eraseAll(uid: String): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        // Invitations lues avant d'être supprimées : supprimer un document absent est refusé pour une invitation
        for (friend in friendsOf(uid).get(Source.SERVER).await().documents) {
            val friendUid = friend.id
            val batch = firestore.batch()
            batch.delete(friendDoc(uid, friendUid))
            batch.delete(friendDoc(friendUid, uid))
            for (invite in listOf(inviteDoc(uid, friendUid), inviteDoc(friendUid, uid))) {
                if (invite.get(Source.SERVER).await().exists()) batch.delete(invite)
            }
            batch.commit().await()
        }
        deleteAll(firestore.collection(GAME_INVITES_COLLECTION).whereEqualTo(SocialFields.TO, uid).get(Source.SERVER).await().documents.map { it.reference })
        deleteAll(firestore.collection(GAME_INVITES_COLLECTION).whereEqualTo(SocialFields.FROM, uid).get(Source.SERVER).await().documents.map { it.reference })
        deleteAll(firestore.collection(FRIEND_REQUESTS_COLLECTION).whereEqualTo(SocialFields.TO, uid).get(Source.SERVER).await().documents.map { it.reference })
        deleteAll(
            firestore.collection(FRIEND_REQUESTS_COLLECTION).whereEqualTo(SocialFields.FROM, uid).get(Source.SERVER).await().documents
                .filter { it.getString(SocialFields.STATUS) == STATUS_PENDING || it.refusalExpired() }.map { it.reference },
        )
        deleteAll(duelsOf(uid).get(Source.SERVER).await().documents.map { it.reference })
        presenceDoc(uid).delete().await()
        val codeDoc = userDoc(uid).collection(SOCIAL_COLLECTION).document(SOCIAL_CODE_DOC)
        val mine = codeDoc.get(Source.SERVER).await()
        if (mine.exists()) {
            val batch = firestore.batch()
            decodeMyCode(mine.data)?.let { batch.delete(firestore.collection(FRIEND_CODES_COLLECTION).document(it)) }
            batch.delete(codeDoc)
            batch.commit().await()
        }
    }

    /** Compteur anti-spam `social/limits` : les règles n'en permettent la suppression qu'une fois le profil supprimé. */
    override suspend fun eraseAfterProfile(uid: String): Result<Unit> = socialCall(denied = SocialError.DENIED) {
        // Un signal écrit entre-temps par l'app encore ouverte ne doit pas survivre au compte
        presenceDoc(uid).delete().await()
        limitsDoc(uid).delete().await()
        // Reçus de mise (Clap!) : les règles n'en permettent la suppression qu'à un compte sans profil, pour qu'un compte
        // actif ne puisse pas recréer le reçu d'un match déjà réglé
        deleteAll(userDoc(uid).collection(STAKES_COLLECTION).get(Source.SERVER).await().documents.map { it.reference })
    }

    private suspend fun deleteAll(documents: List<DocumentReference>) {
        documents.chunked(DELETE_BATCH_SIZE).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach(batch::delete)
            batch.commit().await()
        }
    }

    private fun friendFields(name: String) = mapOf(SocialFields.NAME to name, SocialFields.SINCE to FieldValue.serverTimestamp())

    /** Refus (ou retrait après refus) dont l'échéance est passée sur l'horloge de l'appareil, comme `refusalExpired` des règles. */
    private fun DocumentSnapshot.refusalExpired(): Boolean =
        getString(SocialFields.STATUS) in setOf(STATUS_DECLINED, STATUS_WITHDRAWN) &&
            (getTimestamp(SocialFields.EXPIRES_AT)?.toDate()?.time ?: Long.MAX_VALUE) <= now()

    private fun requireUid(): String = currentUid() ?: throw SocialException(SocialError.NOT_SIGNED_IN)

    /**
     * Échéance de conservation de la demande : un refus bloque le renvoi jusque-là. Horloge de l'appareil ; les règles
     * exigent 29 à 31 jours après l'heure du serveur (un appareil décalé de plus d'un jour voit sa demande refusée).
     */
    private fun expiresAt(): Timestamp =
        Timestamp(Date(now() + TimeUnit.DAYS.toMillis(FriendCodeRules.REQUEST_RETENTION_DAYS.toLong())))

    private companion object {
        /** Suppressions par écriture groupée (limite Firestore : 500 opérations). */
        const val DELETE_BATCH_SIZE = 400
    }
}
