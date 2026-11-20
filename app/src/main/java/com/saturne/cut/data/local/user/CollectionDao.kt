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
        WHERE (:hasQuery = 0 OR title LIKE '%' || :query || '%')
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
}