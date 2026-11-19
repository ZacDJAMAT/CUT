package com.saturne.cut.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object MediaTypeCode {
    const val MOVIE = 0
    const val TV = 1
    const val PERSON = 2
}

@Entity(
    tableName = "cards",
    foreignKeys = [
        ForeignKey(
            entity = RarityEntity::class,
            parentColumns = ["id"],
            childColumns = ["rarity_id"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index(value = ["rarity_id"], name = "idx_cards_rarity"),
        Index(value = ["rarity_id", "media_type"], name = "idx_cards_rarity_media"),
        Index(value = ["release_year", "rarity_id"], name = "idx_cards_year_rarity"),
    ],
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "tmdb_id") val tmdbId: Int,
    /** Voir [MediaTypeCode]. */
    @ColumnInfo(name = "media_type") val mediaType: Int,
    val title: String,
    @ColumnInfo(name = "release_year") val releaseYear: Int?,
    /** Chemin TMDB relatif (ex. `/x42.jpg`), à préfixer par l'URL de base + taille d'image. */
    @ColumnInfo(name = "image_path") val imagePath: String,
    @ColumnInfo(name = "rarity_id") val rarityId: Int,
    @ColumnInfo(name = "notoriety_score") val notorietyScore: Double,
    @ColumnInfo(name = "vote_average") val voteAverage: Double?,
    @ColumnInfo(name = "vote_count") val voteCount: Int?,
    @ColumnInfo(name = "mythic_title") val mythicTitle: String?,
    @ColumnInfo(name = "mythic_description") val mythicDescription: String?,
    // Détails affichés à l'ouverture d'un pack (légendaires et mythiques), remplis par tools/data_pipeline/enrich_card_details.py.
    /** Film / série : date ISO `yyyy-MM-dd` de sortie. */
    @ColumnInfo(name = "release_date") val releaseDate: String? = null,
    /** Film / série : noms de genres séparés par `|` (ex. `Drame|Crime`), en français. */
    @ColumnInfo(name = "genres") val genres: String? = null,
    /** Personne : dates ISO `yyyy-MM-dd` de naissance et de décès (null si vivante ou inconnue). */
    @ColumnInfo(name = "birth_date") val birthDate: String? = null,
    @ColumnInfo(name = "death_date") val deathDate: String? = null,
    /** Personne : lieu de naissance libre fourni par TMDB (ex. `Brooklyn, New York, USA`). */
    @ColumnInfo(name = "birth_place") val birthPlace: String? = null,
)
