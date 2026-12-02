package com.saturne.cut.data.local.user

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Représente une carte possédée par l'utilisateur.
 * Les informations de base sont dupliquées (dénormalisées) ici pour permettre
 * un filtrage et un tri ultra-rapide sans avoir besoin de faire des JOIN avec
 * la base de données catalogue (qui se trouve dans un autre fichier .db).
 */
@Entity(tableName = "collected_cards")
data class CollectedCardEntity(
    @PrimaryKey val id: String, // Correspond au TMDB ID sous forme de string, ou à l'ID interne de CutDatabase
    
    val count: Int,
    
    @ColumnInfo(name = "acquired_at")
    val acquiredAt: Long,
    
    // Champs dénormalisés pour le tri et le filtrage direct dans UserDatabase
    @ColumnInfo(name = "media_type")
    val mediaType: Int, // Correspond à MediaTypeCode (0 = MOVIE, 1 = TV, 2 = PERSON)
    
    @ColumnInfo(name = "rarity_id")
    val rarityId: Int, // Correspond à l'ordinal de CardRarity + 1
    
    @ColumnInfo(name = "notoriety_score")
    val notorietyScore: Double,
    
    val title: String, // Pour la recherche textuelle

    // Année de sortie (films et séries) pour le tri ; null pour les personnes et les cartes obtenues avant la v2
    @ColumnInfo(name = "release_year")
    val releaseYear: Int? = null,

    // Synchronisation avec le compte (v3) : exemplaires obtenus pendant la session de cet appareil,
    // et indicateur « pas encore envoyés ». En invité, local_count suit count et dirty reste vrai :
    // à la connexion, toute la collection invitée part dans le compte.
    @ColumnInfo(name = "local_count", defaultValue = "0")
    val localCount: Int = 0,

    @ColumnInfo(defaultValue = "0")
    val dirty: Boolean = false
)