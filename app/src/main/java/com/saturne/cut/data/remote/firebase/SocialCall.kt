package com.saturne.cut.data.remote.firebase

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.SocialException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException

/**
 * Exécute un appel Firestore et range son échec dans une [SocialError] ; un refus des règles devient [denied], faute de
 * cause plus précise. L'annulation de la coroutine se propage.
 */
internal suspend inline fun <T> socialCall(denied: SocialError = SocialError.NETWORK, crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (error: Exception) {
        val typed = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<SocialException>().firstOrNull()
        Result.failure(typed ?: SocialException(error.toSocialError(denied), error))
    }

internal fun Throwable.toSocialError(denied: SocialError): SocialError =
    if (this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.PERMISSION_DENIED) denied else SocialError.NETWORK

/** Documents d'une requête au fil de leurs changements, décodés par [decode] (les illisibles sont ignorés). */
internal fun <T : Any> Query.observeDecoded(decode: (DocumentSnapshot) -> T?): Flow<List<T>> = callbackFlow {
    val registration = addSnapshotListener { snapshot, error ->
        if (error != null) close(SocialException(error.toSocialError(SocialError.NETWORK), error))
        else trySend(snapshot?.documents.orEmpty().mapNotNull(decode))
    }
    awaitClose { registration.remove() }
}

/**
 * Vrai si le compteur anti-spam de [uid] ([field]) date de moins de [cooldownS] secondes sur l'horloge de l'appareil.
 * Appelé après un refus des règles seulement, pour en donner la cause ; une lecture impossible vaut faux.
 */
internal suspend fun FirebaseFirestore.isTooSoon(uid: String, field: String, cooldownS: Int, nowMillis: Long): Boolean {
    val limits = collection(USERS_COLLECTION).document(uid).collection(SOCIAL_COLLECTION).document(SOCIAL_LIMITS_DOC)
    val last = try {
        millis(limits.get(Source.SERVER).await().data?.get(field))
    } catch (e: FirebaseFirestoreException) {
        null
    }
    return last != null && nowMillis - last < TimeUnit.SECONDS.toMillis(cooldownS.toLong())
}
