package com.saturne.cut.data.remote.firebase

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.UserPage
import com.saturne.cut.domain.account.UserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date

/** Profils des comptes CUT dans Firestore (`users/{uid}`). */
class FirestoreProfileStore(private val firestore: FirebaseFirestore) : ProfileStore {

    private val users get() = firestore.collection(USERS_COLLECTION)

    override fun observeProfile(uid: String): Flow<UserProfile?> = callbackFlow {
        val registration = users.document(uid).addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(AccountException(error.toAccountErrorKind(), error))
            } else {
                trySend(snapshot?.toUserProfile())
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun fetchProfileFromServer(uid: String): Result<UserProfile?> = firebaseCall {
        users.document(uid).get(Source.SERVER).await().toUserProfile()
    }

    override suspend fun createProfileIfMissing(
        uid: String,
        email: String,
        displayName: String,
        authMethod: AuthMethod,
    ): Result<Unit> = firebaseCall {
        val document = users.document(uid)
        if (!document.get().await().exists()) document.set(newProfileFields(email, displayName, authMethod)).await()
        Unit
    }

    override suspend fun updateDisplayName(uid: String, displayName: String): Result<Unit> = update(
        uid, UserFields.DISPLAY_NAME to displayName,
    )

    override suspend fun updateShowcase(uid: String, cardIds: List<String>): Result<Unit> = update(
        uid, UserFields.SHOWCASE to cardIds,
    )

    override suspend fun setRole(uid: String, role: Role): Result<Unit> = update(
        uid, UserFields.ROLE to role.storageKey,
    )

    override suspend fun updateTutorialProgress(uid: String, progress: AccountTutorialProgress): Result<Unit> = firebaseCall {
        users.document(uid).update(progress.toFields() + (UserFields.UPDATED_AT to FieldValue.serverTimestamp())).await()
        Unit
    }

    override suspend fun adjustWallet(uid: String, billets: Int, statuettes: Int): Result<Unit> = firebaseCall {
        val changes = walletChanges(billets, statuettes)
        // Le cache local applique l'écriture tout de suite (l'écoute du profil l'émet) : hors ligne, l'accusé du serveur
        // n'arrive qu'à la reconnexion, on n'attend donc pas plus que [WRITE_ACK_TIMEOUT_MS]. Un refus du serveur reste
        // une exception ici ; passé le délai, l'écriture reste en attente et le solde affiché se corrige si elle est refusée.
        withTimeoutOrNull(WRITE_ACK_TIMEOUT_MS) { users.document(uid).update(changes).await() }
        Unit
    }

    override suspend fun adjustWalletLocally(uid: String, billets: Int, statuettes: Int): Result<Unit> = firebaseCall {
        // Appliquée au cache local dès l'appel ; l'accusé du serveur n'est pas attendu
        users.document(uid).update(walletChanges(billets, statuettes))
        Unit
    }

    private fun walletChanges(billets: Int, statuettes: Int): Map<String, Any> = buildMap {
        if (billets != 0) put(UserFields.BILLETS, FieldValue.increment(billets.toLong()))
        if (statuettes != 0) put(UserFields.STATUETTES, FieldValue.increment(statuettes.toLong()))
        put(UserFields.UPDATED_AT, FieldValue.serverTimestamp())
    }

    override suspend fun updatePackRefill(uid: String, anchorMs: Long): Result<Unit> = firebaseCall {
        val changes = mapOf(
            UserFields.PACKS_REFILL_AT to Timestamp(Date(anchorMs)),
            UserFields.UPDATED_AT to FieldValue.serverTimestamp(),
        )
        // Même attente bornée que [adjustWallet] : hors ligne, l'écriture part à la reconnexion
        withTimeoutOrNull(WRITE_ACK_TIMEOUT_MS) { users.document(uid).update(changes).await() }
        Unit
    }

    override suspend fun listUsers(afterCursor: UserCursor?): Result<UserPage> = firebaseCall {
        // L'identifiant du document départage deux e-mails égaux : la pagination ne saute ni ne répète personne
        val ordered = users.orderBy(UserFields.EMAIL).orderBy(FieldPath.documentId()).limit(USERS_PAGE_SIZE.toLong())
        val query = if (afterCursor == null) ordered else ordered.startAfter(afterCursor.email, afterCursor.uid)
        val documents = query.get().await().documents
        val last = documents.lastOrNull()
        UserPage(
            users = documents.mapNotNull { it.toUserProfile() },
            // Page pleine : il peut en rester d'autres, on reprendra après le dernier document lu
            nextCursor = if (documents.size == USERS_PAGE_SIZE && last != null) {
                UserCursor(last.getString(UserFields.EMAIL).orEmpty(), last.id)
            } else {
                null
            },
        )
    }

    override suspend fun deleteProfile(uid: String): Result<Unit> = firebaseCall {
        users.document(uid).delete().await()
        Unit
    }

    /** Mise à jour d'un champ, horodatée : les règles n'acceptent que les champs modifiés plus `updatedAt`. */
    private suspend fun update(uid: String, change: Pair<String, Any>): Result<Unit> = firebaseCall {
        users.document(uid).update(mapOf(change, UserFields.UPDATED_AT to FieldValue.serverTimestamp())).await()
        Unit
    }

    private companion object {
        /** Taille d'une page de la liste d'administration. */
        const val USERS_PAGE_SIZE = 50

        /** Attente maximale de l'accusé du serveur pour une écriture de portefeuille ou de recharge des packs. */
        const val WRITE_ACK_TIMEOUT_MS = 3_000L
    }
}
