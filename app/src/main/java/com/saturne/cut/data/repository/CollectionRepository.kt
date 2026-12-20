package com.saturne.cut.data.repository

import com.saturne.cut.domain.collection.TitleSearch
import android.content.Context
import androidx.room.withTransaction
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.user.CollectedCardEntity
import com.saturne.cut.data.local.user.UserDatabase
import com.saturne.cut.domain.collection.CardGroupCount
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class CollectionRepository(context: Context) {
    private val database = UserDatabase.getDatabase(context)
    private val userDao = database.collectionDao()
    
    /**
     * Ajoute ou met à jour une liste de cartes obtenues dans un booster.
     * Le tout est fait dans une seule transaction : un pack avec deux fois la même carte
     * incrémente bien deux fois, et une écriture concurrente ne peut pas fausser les comptes.
     * @return L'ensemble des IDs (tmdbId) des cartes qui étaient NOUVELLES (count = 0 avant ajout).
     */
    suspend fun addCardsToCollection(cards: List<CutCardModel>): Set<String> = withContext(Dispatchers.IO) {
        val newCardIds = mutableSetOf<String>()
        val currentTime = System.currentTimeMillis()
        
        database.withTransaction {
            cards.forEach { card ->
                val existing = userDao.getCollectedCardById(card.id)

                if (existing == null) {
                    // Première fois qu'on obtient cette carte
                    newCardIds.add(card.id)

                    val mediaType = when (card.kind) {
                        CardKind.MOVIE -> MediaTypeCode.MOVIE
                        CardKind.SERIES -> MediaTypeCode.TV
                        else -> MediaTypeCode.PERSON
                    }

                    userDao.insertOrUpdate(
                        CollectedCardEntity(
                            id = card.id,
                            count = 1,
                            acquiredAt = currentTime,
                            mediaType = mediaType,
                            rarityId = card.rarity.ordinal + 1,
                            notorietyScore = card.notorietyScore ?: 0.0,
                            title = card.name,
                            // `subtitle` = année de sortie pour les films et séries uniquement
                            releaseYear = if (mediaType == MediaTypeCode.PERSON) null else card.subtitle?.trim()?.toIntOrNull(),
                            // Exemplaire obtenu sur cet appareil : il partira dans le compte (aucun réseau ici)
                            localCount = 1,
                            dirty = true
                        )
                    )
                } else {
                    // On l'avait déjà, on incrémente le compte (et la part de cet appareil, à envoyer)
                    userDao.update(
                        existing.copy(count = existing.count + 1, localCount = existing.localCount + 1, dirty = true)
                    )
                }
            }
        }

        newCardIds
    }
    
    /**
     * Récupère le compte actuel pour un set d'IDs donné (utile pour l'UI du pack opening)
     */
    suspend fun getOwnedCountsForIds(cardIds: List<String>): Map<String, Int> =
        getOwnedForIds(cardIds).mapValues { it.value.count }

    /** Entrées de collection (exemplaires, date d'obtention) des IDs donnés ; les cartes non possédées sont absentes. */
    suspend fun getOwnedForIds(cardIds: List<String>): Map<String, CollectedCardEntity> = withContext(Dispatchers.IO) {
        userDao.getCollectedCardsByIds(cardIds).associateBy { it.id }
    }
    
    /** Identifiants SQL des cartes possédées : l'anti-doublon du tirage lit la vraie collection. */
    suspend fun ownedSqlIds(): Set<Int> = withContext(Dispatchers.IO) {
        userDao.getAllIds().mapNotNullTo(HashSet(), String::toIntOrNull)
    }

    // =========================================================================
    // REQUÊTES GALERIE (OBSERVABLES VIA FLOW)
    // =========================================================================
    
    fun observeCollectionCount(): Flow<Int> = userDao.observeUniqueCardCount()

    /** Change à chaque ajout de carte (y compris les doublons) : sert de déclencheur de rafraîchissement. */
    fun observeTotalCardCount(): Flow<Int?> = userDao.observeTotalCardCount()

    /** Progression de la collection (possédées / total, par rareté et par type), mise à jour à chaque ajout. */
    fun observeProgress(catalogCounts: List<CardGroupCount>): Flow<CollectionProgress> =
        userDao.observeOwnedGroupCounts().map { owned -> CollectionProgress.of(owned, catalogCounts) }

    fun observeFilteredCollection(
        query: String = "",
        selectedKinds: Set<CardKind> = emptySet(),
        selectedRarities: Set<CardRarity> = emptySet(),
        sortBy: String = "score_desc" // score_desc, score_asc, rarity_desc, rarity_asc, alpha, year, recent, count
    ): Flow<List<CollectedCardEntity>> {
        val mediaTypesList = selectedKinds.map { kind ->
            when (kind) {
                CardKind.MOVIE -> MediaTypeCode.MOVIE
                CardKind.SERIES -> MediaTypeCode.TV
                CardKind.ACTOR, CardKind.DIRECTOR -> MediaTypeCode.PERSON
            }
        }

        val rarityIdsList = selectedRarities.map { rarity ->
            rarity.ordinal + 1
        }

        val trimmedQuery = query.trim()
        val hasQuery = if (trimmedQuery.isNotBlank()) 1 else 0
        val hasTypes = if (mediaTypesList.isNotEmpty()) 1 else 0
        val hasRarities = if (rarityIdsList.isNotEmpty()) 1 else 0
        
        return userDao.observeFilteredCards(
            query = TitleSearch.globPattern(trimmedQuery),
            hasQuery = hasQuery,
            mediaTypes = mediaTypesList.ifEmpty { listOf(-1) },
            hasTypes = hasTypes,
            rarityIds = rarityIdsList.ifEmpty { listOf(-1) },
            hasRarities = hasRarities,
            sortBy = sortBy
        )
    }
}