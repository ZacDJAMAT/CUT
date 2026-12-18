package com.saturne.cut.data.remote.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.domain.social.SocialException
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/**
 * Code ami d'un compte : `friendCodes/{code}` et `users/{uid}/social/code`, créés ensemble (les règles exigent les deux
 * dans la même écriture). Un code se tire au hasard ; s'il est déjà pris, nouveau tirage.
 */
internal class FirestoreFriendCodes(
    private val firestore: FirebaseFirestore,
    private val random: Random = Random.Default,
) {
    private fun codeDoc(code: String) = firestore.collection(FRIEND_CODES_COLLECTION).document(code)

    private fun myCodeDoc(uid: String): DocumentReference =
        firestore.collection(USERS_COLLECTION).document(uid).collection(SOCIAL_COLLECTION).document(SOCIAL_CODE_DOC)

    /** Code du compte [uid], créé s'il manque. Échec réseau (ou [MAX_ATTEMPTS] tirages pris) : [SocialException]. */
    suspend fun myCode(uid: String): String {
        existing(uid)?.let { return it }
        repeat(MAX_ATTEMPTS) {
            val code = FriendCodeRules.newCode(random)
            try {
                // Transaction : le code n'est pris que s'il n'existe pas encore (lecture et création atomiques)
                firestore.runTransaction { tx ->
                    if (tx.get(codeDoc(code)).exists()) throw CodeTaken()
                    tx.set(codeDoc(code), mapOf(SocialFields.UID to uid, SocialFields.CREATED_AT to FieldValue.serverTimestamp()))
                    tx.set(myCodeDoc(uid), mapOf(SocialFields.CODE to code, SocialFields.CREATED_AT to FieldValue.serverTimestamp()))
                }.await()
                return code
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (e: Exception) {
                val taken = generateSequence<Throwable>(e) { it.cause }.any { it is CodeTaken }
                val denied = e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                if (!taken && !denied) throw e
                // Refus : le compte a peut-être reçu son code d'un autre appareil entre-temps
                if (denied) existing(uid)?.let { return it }
            }
        }
        throw SocialException(SocialError.NETWORK)
    }

    private suspend fun existing(uid: String): String? = decodeMyCode(myCodeDoc(uid).get().await().data)

    private class CodeTaken : Exception()

    private companion object {
        /** Tirages tentés avant d'abandonner (une collision est déjà improbable : 32^8 codes). */
        const val MAX_ATTEMPTS = 5
    }
}
