package com.saturne.cut.data.remote.firebase

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineMatchException
import com.saturne.cut.domain.battle.online.StakeLedger
import com.saturne.cut.domain.battle.online.StakeReceipt
import com.saturne.cut.domain.battle.online.StakeStep
import com.saturne.cut.domain.battle.online.StakeStore
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException

/**
 * Reçus de mise dans Firestore (`users/{uid}/stakes/{code}` : `paid`, `settled`, `updatedAt`). Chaque [sync] est une
 * transaction : lecture du reçu, du match et du solde, puis écriture du reçu et du nouveau solde ensemble, comme
 * l'exigent `firestore.rules`. Une transaction ne passe qu'en ligne : hors ligne, l'appel échoue et sera refait (fin du
 * match, lancement de l'app). [currentUid] : compte connecté, lu à chaque appel ; [now] : horloge de l'appareil (match
 * expiré sans fin, jugé aussi par l'heure du serveur dans les règles).
 */
class FirestoreStakeStore(
    private val firestore: FirebaseFirestore,
    private val currentUid: () -> String?,
    private val now: () -> Long = System::currentTimeMillis,
) : StakeStore {

    private fun user(uid: String) = firestore.collection(USERS_COLLECTION).document(uid)

    private fun receipt(uid: String, code: String) = user(uid).collection(STAKES_COLLECTION).document(code)

    override suspend fun sync(code: String): Result<Unit> = stakeCall {
        val uid = currentUid() ?: throw OnlineMatchException(OnlineError.NOT_SIGNED_IN)
        val receiptRef = receipt(uid, code)
        val userRef = user(uid)
        val matchRef = firestore.collection(ONLINE_MATCHES_COLLECTION).document(code)
        firestore.runTransaction { tx ->
            val current = decodeReceipt(tx.get(receiptRef).data)
            // Déjà réglé : ni le match ni le solde ne sont relus
            if (current?.settled == true) return@runTransaction
            val snapshot = tx.get(matchRef)
            val match = decodeMatch(code, snapshot.data)
            // Match présent mais illisible (autre version, champ altéré) : ce n'est pas un match disparu, rien n'est écrit
            if (snapshot.exists() && match == null) return@runTransaction
            val balance = (tx.get(userRef).getLong(UserFields.BILLETS) ?: 0L).toInt()
            val (paid, settled, change) = when (val step = StakeLedger.reconcile(current, match, uid, balance, now())) {
                StakeStep.None -> return@runTransaction
                is StakeStep.Pay -> Triple(step.paid, false, -step.debit)
                is StakeStep.Settle -> Triple(step.paid, true, step.credit)
            }
            tx.set(receiptRef, mapOf(StakeFields.PAID to paid, StakeFields.SETTLED to settled, StakeFields.UPDATED_AT to FieldValue.serverTimestamp()))
            // Solde exact (pas d'incrément) : les règles comparent l'avant et l'après de cette même écriture
            tx.update(userRef, mapOf(UserFields.BILLETS to balance + change, UserFields.UPDATED_AT to FieldValue.serverTimestamp()))
            Unit
        }.await()
    }

    override suspend fun unsettled(): Result<List<String>> = stakeCall {
        val uid = currentUid() ?: throw OnlineMatchException(OnlineError.NOT_SIGNED_IN)
        user(uid).collection(STAKES_COLLECTION).whereEqualTo(StakeFields.SETTLED, false)
            .get(Source.SERVER).await().documents.map { it.id }
    }
}

internal const val STAKES_COLLECTION = "stakes"

internal object StakeFields {
    const val PAID = "paid"
    const val SETTLED = "settled"
    const val UPDATED_AT = "updatedAt"
}

/** Reçu lu ; null s'il n'existe pas. Un reçu illisible est traité comme réglé : rien n'est écrit par-dessus. */
internal fun decodeReceipt(data: Map<String, Any?>?): StakeReceipt? {
    if (data == null) return null
    val paid = (data[StakeFields.PAID] as? Long)?.toInt()
    val settled = data[StakeFields.SETTLED] as? Boolean
    return if (paid == null || settled == null) StakeReceipt(paid = 0, settled = true) else StakeReceipt(paid, settled)
}

private suspend inline fun <T> stakeCall(crossinline block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (error: Exception) {
    Result.failure(error)
}
