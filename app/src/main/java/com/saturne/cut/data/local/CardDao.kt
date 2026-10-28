package com.saturne.cut.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.SkipQueryVerification

@Dao
interface CardDao {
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

    /**
     * Recherche FTS4 (`cards_fts` n'est pas une entité Room, d'où l'absence de vérification à la compilation).
     * FTS4 et non FTS5 : le SQLite système d'Android n'embarque pas fts5. Construire [ftsQuery] avec [toFtsPrefixQuery] pour échapper la saisie utilisateur.
     */
    @SkipQueryVerification
    @Query(
        """SELECT c.* FROM cards c
           JOIN cards_fts ON cards_fts.rowid = c.id
           WHERE cards_fts MATCH :ftsQuery
           LIMIT :limit""",
    )
    suspend fun search(ftsQuery: String, limit: Int = 30): List<CardEntity>
}

/** "amélie pou" → `amélie* pou*` (ET logique, préfixe sur chaque mot) ; null si rien d'exploitable. */
fun String.toFtsPrefixQuery(): String? =
    split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.isNotEmpty() }
        .joinToString(" ") { "$it*" }
        .ifEmpty { null }
