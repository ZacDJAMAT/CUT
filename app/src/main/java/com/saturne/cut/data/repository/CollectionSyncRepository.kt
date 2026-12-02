package com.saturne.cut.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.saturne.cut.data.local.user.CollectedCardEntity
import com.saturne.cut.data.local.user.UserDatabase
import com.saturne.cut.domain.account.LocalCollectionStore
import com.saturne.cut.domain.collection.CollectionMerge
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Accès à la collection locale pour la synchronisation avec le compte : instantané, remplacement,
 * application des cartes distantes et suivi des cartes à envoyer.
 * Séparé de [CollectionRepository] : l'ouverture de pack et la galerie n'en dépendent pas.
 */
class CollectionSyncRepository(context: Context) : LocalCollectionStore {
    private val database = UserDatabase.getDatabase(context)
    private val dao = database.collectionDao()

    override suspend fun mergeGuestInto(remote: List<RemoteCard>, keepGuest: Boolean) = withContext(Dispatchers.IO) {
        database.withTransaction {
            val guest = if (keepGuest) dao.getAll().map { it.toOwnedCard() } else emptyList()
            val merged = CollectionMerge.mergeGuest(guest, remote)
            dao.deleteAll()
            dao.insertOrUpdateAll(merged.map { it.toEntity() })
        }
    }

    override suspend fun resetLocalShares() = withContext(Dispatchers.IO) { dao.resetLocalShares() }

    override suspend fun markAllUnsent() = withContext(Dispatchers.IO) { dao.markAllUnsent() }

    /** Vide la collection (déconnexion, changement de compte, suppression du compte). */
    override suspend fun clear() = withContext(Dispatchers.IO) { dao.deleteAll() }

    /**
     * Applique des cartes reçues du compte. Lecture et écriture dans la même transaction :
     * une ouverture de pack simultanée ne peut pas être écrasée par une valeur calculée avant elle.
     */
    override suspend fun applyRemote(changes: List<RemoteCard>, sessionId: String) = withContext(Dispatchers.IO) {
        if (changes.isEmpty()) return@withContext
        database.withTransaction {
            // Par tranches : SQLite limite le nombre de paramètres d'une requête `IN (...)`
            changes.chunked(MAX_IDS_PER_QUERY).forEach { chunk ->
                val localById = dao.getCollectedCardsByIds(chunk.map { it.id }).associateBy { it.id }
                val updated = chunk.mapNotNull { remote ->
                    CollectionMerge.applyRemote(localById[remote.id]?.toOwnedCard(), remote, sessionId)
                }
                dao.insertOrUpdateAll(updated.map { it.toEntity() })
            }
        }
    }

    /** Prochain lot de cartes dont la part locale reste à envoyer. */
    override suspend fun dirtyBatch(limit: Int): List<OwnedCard> = withContext(Dispatchers.IO) {
        dao.getDirty(limit).map { it.toOwnedCard() }
    }

    /** Marque les cartes envoyées, sauf celles dont la part locale a changé pendant l'envoi. */
    override suspend fun markSent(sent: List<OwnedCard>) = withContext(Dispatchers.IO) {
        database.withTransaction {
            sent.forEach { dao.clearDirtyIfUnchanged(it.id, it.localCount) }
        }
    }

    /** Nombre de cartes pas encore envoyées au compte. */
    override fun observeDirtyCount(): Flow<Int> = dao.observeDirtyCount()

    /** Collection entière, meilleures cartes d'abord : alimente la vitrine et son éditeur. */
    fun observeRanking(): Flow<List<OwnedCard>> = dao.observeRanking().map { rows -> rows.map { it.toOwnedCard() } }

    private companion object {
        /** Sous la limite historique de 999 paramètres de SQLite. */
        const val MAX_IDS_PER_QUERY = 500
    }
}

private fun CollectedCardEntity.toOwnedCard() = OwnedCard(
    id = id,
    count = count,
    localCount = localCount,
    acquiredAt = acquiredAt,
    mediaType = mediaType,
    rarityId = rarityId,
    notorietyScore = notorietyScore,
    title = title,
    releaseYear = releaseYear,
    dirty = dirty,
)

private fun OwnedCard.toEntity() = CollectedCardEntity(
    id = id,
    count = count,
    acquiredAt = acquiredAt,
    mediaType = mediaType,
    rarityId = rarityId,
    notorietyScore = notorietyScore,
    title = title,
    releaseYear = releaseYear,
    localCount = localCount,
    dirty = dirty,
)
