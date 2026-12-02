package com.saturne.cut.data.local.user

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Un deck du joueur. Les règles de composition vivent dans `domain/deck`, la base ne garde que la liste des cartes. */
@Entity(tableName = "decks")
data class DeckEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Ids de la base du catalogue, séparés par des virgules (12 au plus). */
    @ColumnInfo(name = "card_ids") val cardIds: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    /** Deck choisi pour jouer : un seul à la fois. */
    @ColumnInfo(name = "is_active") val isActive: Boolean = false,
) {
    fun cardIdList(): List<Int> = cardIds.split(',').mapNotNull { it.toIntOrNull() }
}
