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

/**
 * Codes de filtrage par type de carte dans les requêtes du catalogue (`mediaTypes`) : ceux de [MediaTypeCode] pour les films et
 * séries, et 10 + [PersonRoleCode] pour les personnes (10 = acteur, 11 = réalisateur). Voir l'expression CASE de `CardDao`.
 */
object KindFilterCode {
    const val MOVIE = MediaTypeCode.MOVIE
    const val TV = MediaTypeCode.TV
    const val ACTOR = 10 + PersonRoleCode.ACTOR
    const val DIRECTOR = 10 + PersonRoleCode.DIRECTOR
}

/** Valeurs de `cards.person_role` : le rôle joué par défaut par une personne en combat (bonus d'ATK ou de PV). */
object PersonRoleCode {
    const val ACTOR = 0
    const val DIRECTOR = 1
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
    /**
     * Stats de combat précalculées (CineClap/03-stats/calcul-stats.md), écrites par `tools/data_pipeline/apply_card_stats.py`
     * depuis la formule Kotlin (`CardStatsPool`). Une mythique a le coût de son équivalent non mythique + 1 et les stats de
     * cet équivalent. Toutes nulles si la base n'a pas été traitée. [statsVersion] vaut `FormulaConfig.statsVersion` au moment du calcul.
     */
    val cost: Int? = null,
    /** ATK et PV d'un film ou d'une série ; nuls pour une personne. */
    val atk: Int? = null,
    val pv: Int? = null,
    /** Bonus d'ATK si la personne joue un acteur, de PV si elle joue un réalisateur (la base ne distingue pas encore les deux) ; nuls pour un film. */
    @ColumnInfo(name = "actor_bonus") val actorBonus: Int? = null,
    @ColumnInfo(name = "director_bonus") val directorBonus: Int? = null,
    /** Part d'ATK du budget (curseur) d'un film : < 0,4 tank, > 0,6 canon de verre. */
    @ColumnInfo(name = "atk_share") val atkShare: Double? = null,
    @ColumnInfo(name = "stats_version") val statsVersion: Int? = null,
    /**
     * Saga (collection TMDB) d'un film, seulement si au moins un autre film de la base en fait partie ; nuls sinon, et pour
     * les séries (TMDB n'a pas de collection de séries). Ajouté par `tools/data_pipeline/apply_card_links.py`.
     */
    @ColumnInfo(name = "saga_id") val sagaId: Int? = null,
    @ColumnInfo(name = "saga_name") val sagaName: String? = null,
    /** Spécialité d'une personne (voir [PersonRoleCode]) ; nul pour un film ou une série. */
    @ColumnInfo(name = "person_role") val personRole: Int? = null,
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
