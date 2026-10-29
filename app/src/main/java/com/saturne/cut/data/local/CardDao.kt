package com.saturne.cut.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.SkipQueryVerification

@Dao
interface CardDao {

    @Query("""
        SELECT * FROM cards 
        WHERE (:query IS NULL OR title LIKE '%' || :query || '%') 
          AND (:mediaType IS NULL OR media_type = :mediaType) 
          AND (:rarityId IS NULL OR rarity_id = :rarityId)
        ORDER BY notoriety_score DESC 
        LIMIT :limit
    """)
    suspend fun getFilteredCards(
        query: String?,
        mediaType: Int?,
        rarityId: Int?,
        limit: Int = 50
    ): List<CardEntity>
    @Query("SELECT * FROM rarities ORDER BY id")
    suspend fun rarities(): List<RarityEntity>

    /** Index couvrant `idx_cards_rarity` : aucune lecture de la table `cards`. */
    @Query("SELECT id FROM cards WHERE rarity_id = :rarityId")
    suspend fun idsByRarity(rarityId: Int): List<Int>

    @Query("SELECT id FROM cards WHERE rarity_id = :rarityId AND media_type = :mediaType")
    suspend fun idsByRarityAndType(rarityId: Int, mediaType: Int): List<Int>

    @Query("SELECT id FROM cards WHERE release_year BETWEEN :fromYear AND :toYear AND rarity_id = :rarityId")
    suspend fun idsByYearRangeAndRarity(fromYear: Int, toYear: Int, rarityId: Int): List<Int>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun byId(id: Int): CardEntity?

    @Query("SELECT * FROM cards WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Int>): List<CardEntity>

    /** Tirage SQL uniforme au sein d'une rareté (~1 ms pour 12 k lignes). Préférer [CardDrawer] pour les packs. */
    @Query("SELECT * FROM cards WHERE rarity_id = :rarityId ORDER BY RANDOM() LIMIT 1")
    suspend fun randomOfRarity(rarityId: Int): CardEntity?

    @Query("SELECT * FROM cards ORDER BY notoriety_score DESC LIMIT :limit")
    suspend fun getTopCards(limit: Int): List<CardEntity>

    /**
     * Recherche textuelle simple (LIKE)
     */
    @Query("SELECT * FROM cards WHERE title LIKE '%' || :query || '%' ORDER BY notoriety_score DESC LIMIT :limit")
    suspend fun search(query: String, limit: Int = 50): List<CardEntity>

    /**
     * Filtrage multi-critères combiné par listes (gère parfaitement plusieurs raretés ou types sélectionnés en même temps).
     */
    @Query("""
        SELECT * FROM cards 
        WHERE (:hasQuery = 0 OR title LIKE '%' || :query || '%')
          AND (:hasTypes = 0 OR media_type IN (:mediaTypes))
          AND (:hasRarities = 0 OR rarity_id IN (:rarityIds))
        ORDER BY notoriety_score DESC 
        LIMIT :limit
    """)
    suspend fun getFilteredCards(
        query: String,
        hasQuery: Int,
        mediaTypes: List<Int>,
        hasTypes: Int,
        rarityIds: List<Int>,
        hasRarities: Int,
        limit: Int = 50
    ): List<CardEntity>

    // FILTRAGE MULTI-CRITÈRES PROPRE DANS LE DAO :
    @Query("SELECT * FROM cards WHERE (:mediaType IS NULL OR media_type = :mediaType) AND (:rarityId IS NULL OR rarity_id = :rarityId) ORDER BY notoriety_score DESC LIMIT :limit")
    suspend fun filterCards(mediaType: Int?, rarityId: Int?, limit: Int = 50): List<CardEntity>

    @Query("SELECT * FROM cards WHERE title LIKE '%' || :query || '%' AND (:mediaType IS NULL OR media_type = :mediaType) AND (:rarityId IS NULL OR rarity_id = :rarityId) ORDER BY notoriety_score DESC LIMIT :limit")
    suspend fun searchAndFilterCards(query: String, mediaType: Int?, rarityId: Int?, limit: Int = 50): List<CardEntity>

    /** "amélie pou" → `amélie* pou*` (ET logique, préfixe sur chaque mot) ; null si rien d'exploitable. */
    fun String.toFtsPrefixQuery(): String? =
        split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }
            .joinToString(" ") { "$it*" }
            .ifEmpty { null }


}