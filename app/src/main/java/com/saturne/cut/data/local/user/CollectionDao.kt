package com.saturne.cut.data.local.user

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.saturne.cut.domain.collection.CardGroupCount
import kotlinx.coroutines.flow.Flow

@Dao
interface CollectionDao {
    
    @Query("SELECT * FROM collected_cards WHERE id = :cardId")
    suspend fun getCollectedCardById(cardId: String): CollectedCardEntity?

    /** Identifiants de toutes les cartes possédées (anti-doublon du tirage). */
    @Query("SELECT id FROM collected_cards")
    suspend fun getAllIds(): List<String>

    @Query("SELECT * FROM collected_cards WHERE id IN (:cardIds)")
    suspend fun getCollectedCardsByIds(cardIds: List<String>): List<CollectedCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(card: CollectedCardEntity)
    
    @Update
    suspend fun update(card: CollectedCardEntity)

    /**
     * Retourne toute la collection, observée en temps réel.
     * Pour une galerie de grande taille (20k cartes max), cela reste jouable en Flow,
     * mais on préférera exposer des requêtes filtrées pour optimiser la RAM.
     */
    @Query("SELECT * FROM collected_cards ORDER BY acquired_at DESC")
    fun observeAllCards(): Flow<List<CollectedCardEntity>>

    /**
     * Requête multi-critères pour la galerie.
     * Note: Dans SQLite, si une liste est vide, utiliser le filtre `IN` plante ou ne renvoie rien.
     * On contourne avec des booléens (`hasTypes`, `hasRarities`).
     */
    @Query("""
        SELECT * FROM collected_cards 
        WHERE (:hasQuery = 0 OR title GLOB :query)
          AND (:hasTypes = 0 OR media_type IN (:mediaTypes))
          AND (:hasRarities = 0 OR rarity_id IN (:rarityIds))
        ORDER BY 
          CASE WHEN :sortBy = 'score_desc' THEN notoriety_score END DESC,
          CASE WHEN :sortBy = 'score_asc' THEN notoriety_score END ASC,
          CASE WHEN :sortBy = 'rarity_desc' THEN rarity_id END DESC,
          CASE WHEN :sortBy = 'rarity_asc' THEN rarity_id END ASC,
          CASE WHEN :sortBy = 'alpha' THEN title END COLLATE NOCASE ASC,
          CASE WHEN :sortBy = 'year' THEN release_year END DESC,
          CASE WHEN :sortBy = 'recent' THEN acquired_at END DESC,
          CASE WHEN :sortBy = 'oldest' THEN acquired_at END ASC,
          CASE WHEN :sortBy = 'count' THEN count END DESC,
          notoriety_score DESC, id ASC
    """)
    fun observeFilteredCards(
        query: String,
        hasQuery: Int,
        mediaTypes: List<Int>,
        hasTypes: Int,
        rarityIds: List<Int>,
        hasRarities: Int,
        sortBy: String // score_desc, score_asc, rarity_desc, rarity_asc, alpha, year, recent, oldest, count
    ): Flow<List<CollectedCardEntity>>
    
    /** Cartes distinctes possédées, par rareté et par type : alimente la progression de la collection. */
    @Query("""
        SELECT rarity_id AS rarityId, media_type AS mediaType, COUNT(*) AS count
        FROM collected_cards GROUP BY rarity_id, media_type
    """)
    fun observeOwnedGroupCounts(): Flow<List<CardGroupCount>>

    @Query("SELECT COUNT(*) FROM collected_cards")
    fun observeUniqueCardCount(): Flow<Int>
    
    @Query("SELECT SUM(count) FROM collected_cards")
    fun observeTotalCardCount(): Flow<Int?>

    // =========================================================================
    // SYNCHRONISATION AVEC LE COMPTE
    // =========================================================================

    @Query("SELECT * FROM collected_cards")
    suspend fun getAll(): List<CollectedCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateAll(cards: List<CollectedCardEntity>)

    @Query("DELETE FROM collected_cards")
    suspend fun deleteAll()

    /** Cartes dont la part locale n'est pas encore envoyée, par lots (un lot Firestore est limité en écritures). */
    @Query("SELECT * FROM collected_cards WHERE dirty = 1 ORDER BY id LIMIT :limit")
    suspend fun getDirty(limit: Int): List<CollectedCardEntity>

    /**
     * Marque une carte comme envoyée, sauf si sa part locale a changé depuis l'envoi
     * (une ouverture de pack pendant l'écriture réseau) : elle repartira au prochain tour.
     */
    @Query("UPDATE collected_cards SET dirty = 0 WHERE id = :id AND local_count = :sentLocalCount")
    suspend fun clearDirtyIfUnchanged(id: String, sentLocalCount: Int)

    /** Base restaurée d'une sauvegarde : les parts locales appartenaient à l'appareil d'origine. */
    @Query("UPDATE collected_cards SET local_count = 0, dirty = 0")
    suspend fun resetLocalShares()

    /** La collection distante a été effacée : tout redevient à envoyer, part locale = total. */
    @Query("UPDATE collected_cards SET local_count = count, dirty = 1")
    suspend fun markAllUnsent()

    @Query("SELECT COUNT(*) FROM collected_cards WHERE dirty = 1")
    fun observeDirtyCount(): Flow<Int>

    /** Collection entière, meilleures cartes d'abord (même ordre que la photo initiale de la vitrine). */
    @Query("SELECT * FROM collected_cards ORDER BY rarity_id DESC, notoriety_score DESC, id ASC")
    fun observeRanking(): Flow<List<CollectedCardEntity>>
}