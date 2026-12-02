package com.saturne.cut.data.remote.firebase

import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.RemoteCollectionStore
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Collection d'un compte dans Firestore (`users/{uid}/cards/{cardId}`). */
class FirestoreCollectionStore(private val firestore: FirebaseFirestore) : RemoteCollectionStore {

    private fun cardsOf(uid: String) =
        firestore.collection(USERS_COLLECTION).document(uid).collection(CARDS_COLLECTION)

    override suspend fun fetchAllCards(uid: String): Result<List<RemoteCard>> = firebaseCall {
        cardsOf(uid).get().await().documents.map { it.toRemoteCard() }
    }

    override fun observeCardChanges(uid: String): Flow<List<RemoteCard>> = callbackFlow {
        val registration = cardsOf(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(AccountException(error.toAccountErrorKind(), error))
                return@addSnapshotListener
            }
            // Une carte n'est supprimée qu'avec le compte entier : seuls ajouts et modifications comptent
            val changed = snapshot?.documentChanges.orEmpty()
                .filter { it.type != DocumentChange.Type.REMOVED }
                .map { it.document.toRemoteCard() }
            if (changed.isNotEmpty()) trySend(changed)
        }
        awaitClose { registration.remove() }
    }.buffer(Channel.UNLIMITED) // aucun changement perdu si l'écriture locale prend du retard

    override suspend fun pushCards(uid: String, sessionId: String, cards: List<OwnedCard>): Result<Unit> =
        firebaseCall {
            val collection = cardsOf(uid)
            val batch = firestore.batch()
            cards.forEach { card ->
                batch.set(collection.document(card.id), card.toSessionFields(sessionId), SetOptions.merge())
            }
            batch.commit().await()
            Unit
        }

    override suspend fun deleteAllCards(uid: String): Result<Unit> = firebaseCall {
        val collection = cardsOf(uid)
        while (true) {
            val page = collection.limit(DELETE_BATCH_SIZE.toLong()).get().await().documents
            if (page.isEmpty()) break
            val batch = firestore.batch()
            page.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    private companion object {
        /** Sous la limite de 500 écritures d'un lot Firestore. */
        const val DELETE_BATCH_SIZE = 400
    }
}
