package com.saturne.cut.domain.account

import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.flow.Flow

/**
 * Session ouverte : le compte [uid] est connecté et la collection de l'appareil lui est rattachée.
 * @property sessionId identifiant tiré à la connexion, sous lequel cet appareil publie sa part de la collection
 */
data class ActiveSession(val uid: String, val sessionId: String)

/** Collection locale vue par la synchronisation (interface : les tests s'en passent de Room). */
interface LocalCollectionStore {
    /**
     * Remplace la collection par la fusion de [remote] et, si [keepGuest], des cartes invitées actuelles
     * (CollectionMerge.mergeGuest). Lecture, fusion et écriture dans une seule transaction : un pack ouvert
     * pendant la connexion ne peut pas être effacé par une fusion calculée avant lui.
     */
    suspend fun mergeGuestInto(remote: List<RemoteCard>, keepGuest: Boolean)
    suspend fun clear()

    /**
     * Base restaurée depuis une sauvegarde : les parts locales sont celles de l'appareil d'origine, pas les nôtres.
     * Remet toutes les parts à 0, sans rien à envoyer ; l'écoute du compte reconstruit les totaux.
     */
    suspend fun resetLocalShares()

    /** Toute la collection redevient à envoyer, part locale = total (la collection distante a été effacée). */
    suspend fun markAllUnsent()
    suspend fun applyRemote(changes: List<RemoteCard>, sessionId: String)
    suspend fun dirtyBatch(limit: Int): List<OwnedCard>
    suspend fun markSent(sent: List<OwnedCard>)
    fun observeDirtyCount(): Flow<Int>
}

/**
 * Propriétaire de la collection de l'appareil, conservé entre deux lancements.
 * Un propriétaire absent signifie que la collection est invitée.
 */
interface CollectionOwnershipStore {
    suspend fun ownerUid(): String?
    suspend fun sessionId(): String?
    suspend fun attach(uid: String, sessionId: String)
    suspend fun detach()
}
