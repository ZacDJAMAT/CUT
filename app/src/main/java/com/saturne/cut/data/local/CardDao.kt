package com.saturne.cut.data.local

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Query
import com.saturne.cut.domain.collection.CardGroupCount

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

    /** Taille du catalogue par rareté et par type (total de la progression de la collection). */
    @Query("""
        SELECT rarity_id AS rarityId, media_type AS mediaType, COUNT(*) AS count
        FROM cards GROUP BY rarity_id, media_type
    """)
    suspend fun catalogGroupCounts(): List<CardGroupCount>

    @Query("SELECT * FROM rarities ORDER BY id")
    suspend fun rarities(): List<RarityEntity>

    /** Index couvrant `idx_cards_rarity` : aucune lecture de la table `cards`. */
    @Query("SELECT id FROM cards WHERE rarity_id = :rarityId")
    suspend fun idsByRarity(rarityId: Int): List<Int>

    @Query("SELECT id FROM cards WHERE rarity_id = :rarityId AND media_type = :mediaType")
    suspend fun idsByRarityAndType(rarityId: Int, mediaType: Int): List<Int>

    /** Cartes d'une case de pack de départ : [personRole] null hors personnes, [maxCost] null sans plafond ; jamais de carte sans coût (hors deck). */
    @Query("""
        SELECT id FROM cards
        WHERE rarity_id = :rarityId AND media_type = :mediaType AND cost IS NOT NULL
          AND (:personRole IS NULL OR person_role = :personRole)
          AND (:maxCost IS NULL OR cost <= :maxCost)
    """)
    suspend fun idsForStarterSlot(rarityId: Int, mediaType: Int, personRole: Int?, maxCost: Int?): List<Int>

    @Query("SELECT id FROM cards WHERE release_year BETWEEN :fromYear AND :toYear AND rarity_id = :rarityId")
    suspend fun idsByYearRangeAndRarity(fromYear: Int, toYear: Int, rarityId: Int): List<Int>

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun byId(id: Int): CardEntity?

    @Query("SELECT * FROM cards WHERE id IN (:ids)")
    suspend fun byIds(ids: List<Int>): List<CardEntity>

    /** Liens de casting entre les cartes de [ids] (la personne et l'œuvre doivent toutes deux en faire partie). */
    @Query("SELECT * FROM card_links WHERE person_card_id IN (:ids) AND work_card_id IN (:ids)")
    suspend fun linksAmong(ids: List<Int>): List<CardLinkEntity>

    /** Toutes les cartes jouables, réduites à ce que demande le générateur de decks de l'IA. */
    @Query("""
        SELECT id, media_type AS mediaType, rarity_id AS rarityId, cost, saga_id AS sagaId, notoriety_score AS notorietyScore
        FROM cards WHERE cost IS NOT NULL
    """)
    suspend fun battlePool(): List<BattlePoolTuple>

    @Query("SELECT * FROM card_links")
    suspend fun allLinks(): List<CardLinkEntity>

    data class BattlePoolTuple(
        val id: Int,
        val mediaType: Int,
        val rarityId: Int,
        val cost: Int,
        val sagaId: Int?,
        val notorietyScore: Double?,
    )

    /** Tirage SQL uniforme au sein d'une rareté (~1 ms pour 12 k lignes). */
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
     * Filtrage multi-critères combiné par listes.
     */
    @Query("""
        SELECT * FROM cards 
        WHERE (:hasQuery = 0 OR title LIKE '%' || :query || '%')
          AND (:hasTypes = 0 OR (CASE WHEN media_type = 2 THEN 10 + COALESCE(person_role, 0) ELSE media_type END) IN (:mediaTypes))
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

    /** Nombre total de cartes du catalogue correspondant aux filtres (pour la pagination). */
    @Query("""
        SELECT COUNT(*) FROM cards 
        WHERE (:hasQuery = 0 OR title GLOB :query)
          AND (:hasTypes = 0 OR (CASE WHEN media_type = 2 THEN 10 + COALESCE(person_role, 0) ELSE media_type END) IN (:mediaTypes))
          AND (:hasRarities = 0 OR rarity_id IN (:rarityIds))
    """)
    suspend fun countFilteredCards(
        query: String,
        hasQuery: Int,
        mediaTypes: List<Int>,
        hasTypes: Int,
        rarityIds: List<Int>,
        hasRarities: Int
    ): Int

    /** Une page du catalogue complet. `sortBy` : score_desc, score_asc, rarity_desc, rarity_asc, alpha, year. */
    @Query("""
        SELECT * FROM cards 
        WHERE (:hasQuery = 0 OR title GLOB :query)
          AND (:hasTypes = 0 OR (CASE WHEN media_type = 2 THEN 10 + COALESCE(person_role, 0) ELSE media_type END) IN (:mediaTypes))
          AND (:hasRarities = 0 OR rarity_id IN (:rarityIds))
        ORDER BY 
          CASE WHEN :sortBy = 'score_desc' THEN notoriety_score END DESC,
          CASE WHEN :sortBy = 'score_asc' THEN notoriety_score END ASC,
          CASE WHEN :sortBy = 'rarity_desc' THEN rarity_id END DESC,
          CASE WHEN :sortBy = 'rarity_asc' THEN rarity_id END ASC,
          CASE WHEN :sortBy = 'alpha' THEN title END COLLATE NOCASE ASC,
          CASE WHEN :sortBy = 'year' THEN release_year END DESC,
          notoriety_score DESC, id ASC
        LIMIT :limit OFFSET :offset
    """)
    suspend fun getFilteredCardsPage(
        query: String,
        hasQuery: Int,
        mediaTypes: List<Int>,
        hasTypes: Int,
        rarityIds: List<Int>,
        hasRarities: Int,
        sortBy: String,
        limit: Int,
        offset: Int
    ): List<CardEntity>

    /**
     * Une page du catalogue pour la construction de deck, par coût puis par titre. [mediaTypes] : les [MediaTypeCode] montrés,
     * ignorés si [hasTypes] vaut 0. [costMask] : un bit par coût exact, le bit 5 pour « 5 et plus » (0 : tous les coûts). Les cartes sans stats de combat ne
     * peuvent pas entrer dans un deck : elles sont écartées.
     */
    @Query("""
        SELECT * FROM cards
        WHERE cost IS NOT NULL
          AND (:hasQuery = 0 OR title LIKE '%' || :query || '%')
          AND (:hasTypes = 0 OR media_type IN (:mediaTypes))
          AND (:costMask = 0 OR ((:costMask >> MIN(cost, 5)) & 1) = 1)
        ORDER BY cost ASC, notoriety_score DESC, id ASC
        LIMIT :limit OFFSET :offset
    """)
    suspend fun deckCatalogPage(query: String, hasQuery: Int, mediaTypes: List<Int>, hasTypes: Int, costMask: Int, limit: Int, offset: Int): List<CardEntity>

    @Query("SELECT * FROM cards WHERE (:mediaType IS NULL OR media_type = :mediaType) AND (:rarityId IS NULL OR rarity_id = :rarityId) ORDER BY notoriety_score DESC LIMIT :limit")
    suspend fun filterCards(mediaType: Int?, rarityId: Int?, limit: Int = 50): List<CardEntity>

    @Query("SELECT * FROM cards WHERE title LIKE '%' || :query || '%' AND (:mediaType IS NULL OR media_type = :mediaType) AND (:rarityId IS NULL OR rarity_id = :rarityId) ORDER BY notoriety_score DESC LIMIT :limit")
    suspend fun searchAndFilterCards(query: String, mediaType: Int?, rarityId: Int?, limit: Int = 50): List<CardEntity>

    data class CardNotorietyTuple(
        val id: Int,
        @ColumnInfo(name = "notoriety_score") val notorietyScore: Double?
    )

    data class CardMediaTypeTuple(
        val id: Int,
        @ColumnInfo(name = "media_type") val mediaType: Int
    )

    @Query("SELECT id, notoriety_score FROM cards WHERE rarity_id = :rarityId")
    suspend fun getIdAndNotorietyByRarity(rarityId: Int): List<CardNotorietyTuple>

    @Query("SELECT id, media_type FROM cards")
    suspend fun getAllCardMediaTypes(): List<CardMediaTypeTuple>
}