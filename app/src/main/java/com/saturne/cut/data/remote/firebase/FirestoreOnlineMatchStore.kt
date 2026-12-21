package com.saturne.cut.data.remote.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import com.saturne.cut.data.local.CutDatabase
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.IncomingTurn
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.MatchInfo
import com.saturne.cut.domain.battle.online.MatchStatus
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchException
import com.saturne.cut.domain.battle.online.OnlineMatchStore
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.OpenLobby
import com.saturne.cut.domain.battle.online.Seat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Matchs en ligne dans Firestore (`onlineMatches/{code}`, coups dans `turns/{tour}/moves/{A|B}`). Chaque transition est
 * celle qu'accepte `firestore.rules`. Une écriture ne réussit qu'une fois confirmée par le serveur (la tâche Firestore
 * attend l'accusé du serveur) : hors ligne, l'appel reste en attente, à l'appelant de borner l'attente.
 * [currentUid] : compte connecté, lu à chaque appel (le compte peut changer entre deux matchs).
 */
class FirestoreOnlineMatchStore(
    private val firestore: FirebaseFirestore,
    private val currentUid: () -> String?,
    private val roomCount: Int = RealBattleConfig.WITH_ROOMS.roomCount,
    private val catalogVersion: Int = CutDatabase.CATALOG_VERSION,
) : OnlineMatchStore {

    private fun match(code: String) = firestore.collection(ONLINE_MATCHES_COLLECTION).document(code)

    private fun moveDoc(code: String, turn: Int, seat: Seat) =
        match(code).collection(TURNS_COLLECTION).document(turn.toString()).collection(MOVES_COLLECTION).document(seat.moveDocId())

    override suspend fun create(code: String, name: String, deck: List<String>, seedHash: String, public: Boolean, cap: Int?): Result<MatchInfo> =
        onlineCall(denied = OnlineError.CODE_TAKEN) {
            val uid = requireUid()
            val fields = mapOf<String, Any>(
                MatchFields.SEAT_A to uid,
                MatchFields.NAME_A to name,
                MatchFields.DECK_A to deck,
                MatchFields.RULES_VERSION to OnlineProtocol.RULES_VERSION,
                MatchFields.CATALOG_VERSION to catalogVersion,
                MatchFields.SEED_HASH to seedHash,
                MatchFields.STATUS to MatchStatus.WAITING.storageKey(),
                MatchFields.CREATED_AT to FieldValue.serverTimestamp(),
                MatchFields.EXPIRES_AT to expiresAt(),
            ) + (if (public) mapOf(MatchFields.PUBLIC to true) else emptyMap()) +
                // Plafond de mise : sur un salon public seulement (les règles le vérifient contre mon solde)
                (if (public && cap != null) mapOf(MatchFields.CAP_A to cap) else emptyMap())
            // Transaction : le code n'est pris que s'il n'existe pas encore (lecture et création atomiques)
            firestore.runTransaction { tx ->
                if (tx.get(match(code)).exists()) throw OnlineMatchException(OnlineError.CODE_TAKEN)
                tx.set(match(code), fields)
            }.await()
            MatchInfo(
                code, uid, null, name, null, deck, null, OnlineProtocol.RULES_VERSION, catalogVersion, seedHash,
                guestSecret = null, hostSecret = null, status = MatchStatus.WAITING, end = null,
                public = public, capA = cap.takeIf { public },
            )
        }

    override suspend fun openLobbies(): Result<List<OpenLobby>> = onlineCall {
        val uid = requireUid()
        val now = System.currentTimeMillis()
        val freshMs = TimeUnit.SECONDS.toMillis(OnlineProtocol.MATCHMAKING_FRESH_S.toLong())
        // Deux égalités : les règles n'autorisent que cette requête, et aucun index composite n'est nécessaire
        firestore.collection(ONLINE_MATCHES_COLLECTION)
            .whereEqualTo(MatchFields.PUBLIC, true)
            .whereEqualTo(MatchFields.STATUS, MatchStatus.WAITING.storageKey())
            .limit(OPEN_LOBBIES_LIMIT)
            .get(Source.SERVER).await().documents
            .mapNotNull { doc -> decodeMatch(doc.id, doc.data) }
            .filter { it.hostUid != uid && it.rulesVersion == OnlineProtocol.RULES_VERSION && it.catalogVersion == catalogVersion }
            .mapNotNull { info -> info.createdAtMillis?.takeIf { now - it in 0..freshMs }?.let { OpenLobby(info.code, info.hostUid, it) } }
            .sortedBy { it.createdAtMillis }
    }

    override suspend fun join(code: String, name: String, deck: List<String>, guestSecret: String, cap: Int?): Result<MatchInfo> =
        onlineCall(denied = OnlineError.EXPIRED) {
            val uid = requireUid()
            firestore.runTransaction { tx ->
                val snapshot = try {
                    tx.get(match(code))
                } catch (e: FirebaseFirestoreException) {
                    // Lisible seulement en attente ou par ses participants : un match illisible est déjà complet
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) throw OnlineMatchException(OnlineError.MATCH_FULL, e)
                    throw e
                }
                val info = decodeMatch(code, snapshot.data) ?: throw OnlineMatchException(OnlineError.CODE_UNKNOWN)
                checkJoinable(info, uid)
                // Salon misé : mon plafond est obligatoire (les règles l'exigent aussi, borné par mon solde)
                val myCap = if (info.capA != null) cap ?: throw OnlineMatchException(OnlineError.NOT_ENOUGH_BILLETS) else null
                val fields = mapOf(
                    MatchFields.SEAT_B to uid,
                    MatchFields.NAME_B to name,
                    MatchFields.DECK_B to deck,
                    MatchFields.GUEST_SECRET to guestSecret,
                    MatchFields.STATUS to MatchStatus.JOINED.storageKey(),
                ) + (if (myCap != null) mapOf(MatchFields.CAP_B to myCap) else emptyMap())
                tx.update(match(code), fields)
                info.copy(guestUid = uid, guestName = name, guestDeck = deck, guestSecret = guestSecret, status = MatchStatus.JOINED, capB = myCap)
            }.await()
        }

    override suspend fun reveal(code: String, hostSecret: String): Result<Unit> = onlineCall {
        match(code).update(
            mapOf(
                MatchFields.HOST_SECRET to hostSecret,
                MatchFields.STATUS to MatchStatus.PLAYING.storageKey(),
                MatchFields.STARTED_AT to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override fun observe(code: String): Flow<MatchInfo?> = callbackFlow {
        val registration = match(code).addSnapshotListener { snapshot, error ->
            if (error != null) close(OnlineMatchException(error.toOnlineError(OnlineError.CODE_UNKNOWN), error))
            else trySend(decodeMatch(code, snapshot?.data))
        }
        awaitClose { registration.remove() }
    }

    override suspend fun submit(code: String, turn: Int, seat: Seat, move: OnlineTurn, staked: Boolean, acceptsClap: Boolean): Result<Unit> = onlineCall {
        val uid = requireUid()
        val document = moveDoc(code, turn, seat)
        val fields = move.toFields(uid) + mapOf(
            MoveFields.CREATED_AT to FieldValue.serverTimestamp(),
            MoveFields.EXPIRES_AT to expiresAt(),
        )
        if (staked) {
            submitStaked(code, turn, seat, document, fields, acceptsClap)
            return@onlineCall
        }
        try {
            document.set(fields).await()
        } catch (e: FirebaseFirestoreException) {
            // Coups immuables : après la mort du processus, l'envoi repris d'un coup déjà enregistré est refusé ; il est déjà parti
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED || !document.get(Source.SERVER).await().exists()) throw e
        }
    }

    /**
     * Match misé : transaction qui relit le match sur le serveur. Le coup qui suit un Clap! adverse l'accepte dans la même
     * écriture (les règles refusent l'un sans l'autre) ; si l'écran ne l'a pas encore montré ([acceptsClap] faux), rien
     * n'est écrit ([OnlineError.CLAP_UNSEEN]) : on n'accepte pas une mise plus haute sans l'avoir vue.
     */
    private suspend fun submitStaked(
        code: String,
        turn: Int,
        seat: Seat,
        document: DocumentReference,
        fields: Map<String, Any?>,
        acceptsClap: Boolean,
    ) {
        firestore.runTransaction { tx ->
            val info = decodeMatch(code, tx.get(match(code)).data) ?: throw OnlineMatchException(OnlineError.CODE_UNKNOWN)
            // Coups immuables : après la mort du processus, l'envoi repris d'un coup déjà enregistré est déjà parti
            if (tx.get(document).exists()) return@runTransaction
            val accept = info.stake?.mustAccept(seat, turn) == true
            if (accept && !acceptsClap) throw OnlineMatchException(OnlineError.CLAP_UNSEEN)
            tx.set(document, fields)
            if (accept) tx.update(match(code), MatchFields.acceptedOf(seat.opponent), true)
        }.await()
    }

    override suspend fun clap(code: String, seat: Seat, turn: Int): Result<Unit> = onlineCall {
        requireUid()
        // Transaction : hors ligne, échec immédiat plutôt qu'une écriture en attente qui partirait plus tard (Clap! fantôme)
        firestore.runTransaction { tx ->
            val info = decodeMatch(code, tx.get(match(code)).data) ?: throw OnlineMatchException(OnlineError.CODE_UNKNOWN)
            if (info.status != MatchStatus.PLAYING || info.stake?.clapOf(seat) != null) throw OnlineMatchException(OnlineError.NETWORK)
            tx.update(match(code), MatchFields.clapOf(seat), turn.toLong())
        }.await()
    }

    override suspend fun awaitTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn> = onlineCall {
        val data = documentData(moveDoc(code, turn, seat)).filterNotNull().first()
        decodeTurn(data, roomCount)
    }

    override suspend fun fetchTurn(code: String, turn: Int, seat: Seat): Result<IncomingTurn?> = onlineCall {
        // Lecture du serveur : un coup seulement en cache local ne prouve pas qu'il a été reçu
        moveDoc(code, turn, seat).get(Source.SERVER).await().data?.let { decodeTurn(it, roomCount) }
    }

    override suspend fun claim(code: String, turn: Int): Result<Unit> = endMatch(code) { mine ->
        endFields(MatchEnd(EndReason.CLAIM, mine), turn)
    }

    override suspend fun abandon(code: String): Result<Unit> = endMatch(code) { mine ->
        // Avant le reveal (salon seul, ou hôte qui ne révèle pas), la partie n'a pas commencé : fin sans vainqueur
        endFields(MatchEnd(EndReason.ABANDON, if (status == MatchStatus.PLAYING) mine.opponent else null), turn = null)
    }

    override suspend fun finish(code: String, turn: Int, end: MatchEnd): Result<Unit> = endMatch(code) { endFields(end, turn) }

    override suspend fun markDesync(code: String, turn: Int): Result<Unit> = endMatch(code) {
        endFields(MatchEnd(EndReason.DESYNC, winner = null), turn)
    }

    /**
     * Termine le match ([fields] selon le match lu et le siège du joueur). Sans effet si le match est déjà fini : l'autre
     * appareil a écrit la même fin, ou une autre que l'écoute du match fera connaître.
     */
    private suspend fun endMatch(code: String, fields: MatchInfo.(mine: Seat) -> Map<String, Any?>): Result<Unit> = onlineCall {
        val uid = requireUid()
        firestore.runTransaction { tx ->
            val info = decodeMatch(code, tx.get(match(code)).data) ?: throw OnlineMatchException(OnlineError.CODE_UNKNOWN)
            if (info.status != MatchStatus.FINISHED) {
                val mine = Seat.entries.firstOrNull { info.uidOf(it) == uid } ?: throw OnlineMatchException(OnlineError.CODE_UNKNOWN)
                tx.update(match(code), info.fields(mine))
            }
        }.await()
    }

    /** Refus du join vérifiés avant d'écrire, pour un message précis (les règles les refuseraient aussi). */
    private fun checkJoinable(info: MatchInfo, uid: String) {
        if (info.status != MatchStatus.WAITING || info.hostUid == uid) throw OnlineMatchException(OnlineError.MATCH_FULL)
        if (info.rulesVersion != OnlineProtocol.RULES_VERSION || info.catalogVersion != catalogVersion) {
            throw OnlineMatchException(OnlineError.VERSION_MISMATCH)
        }
        val created = info.createdAtMillis ?: throw OnlineMatchException(OnlineError.EXPIRED)
        val age = System.currentTimeMillis() - created
        if (age > TimeUnit.MINUTES.toMillis(OnlineProtocol.LOBBY_TTL_MIN.toLong())) throw OnlineMatchException(OnlineError.EXPIRED)
    }

    private fun endFields(end: MatchEnd, turn: Int?): Map<String, Any?> = buildMap {
        put(MatchFields.STATUS, MatchStatus.FINISHED.storageKey())
        put(MatchFields.ENDED_BY, end.reason.storageKey())
        put(MatchFields.RESULT, end.resultKey())
        put(MatchFields.ENDED_AT, FieldValue.serverTimestamp())
        if (turn != null) put(MatchFields.END_TURN, turn)
    }

    /** Données d'un document au fil de ses changements ; null tant qu'il n'existe pas. */
    private fun documentData(document: DocumentReference): Flow<Map<String, Any?>?> = callbackFlow {
        val registration = document.addSnapshotListener { snapshot: DocumentSnapshot?, error ->
            if (error != null) close(error) else trySend(snapshot?.data)
        }
        awaitClose { registration.remove() }
    }

    private fun requireUid(): String = currentUid() ?: throw OnlineMatchException(OnlineError.NOT_SIGNED_IN)

    /** Échéance de conservation (TTL) : horloge de l'appareil, les règles tolèrent l'écart jusqu'au double de la durée. */
    private fun expiresAt(): Timestamp =
        Timestamp(Date(System.currentTimeMillis() + TimeUnit.HOURS.toMillis(OnlineProtocol.RETENTION_H.toLong())))
}

/**
 * Exécute un appel Firestore et range son échec dans une [OnlineError] ; un refus des règles devient [denied], faute de
 * cause plus précise. L'annulation de la coroutine se propage.
 */
private suspend inline fun <T> onlineCall(denied: OnlineError = OnlineError.NETWORK, crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        val typed = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<OnlineMatchException>().firstOrNull()
        Result.failure(typed ?: OnlineMatchException(error.toOnlineError(denied), error))
    }

private fun Throwable.toOnlineError(denied: OnlineError): OnlineError =
    if (this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.PERMISSION_DENIED) denied else OnlineError.NETWORK

/** Salons publics lus au plus par recherche. */
private const val OPEN_LOBBIES_LIMIT = 10L
