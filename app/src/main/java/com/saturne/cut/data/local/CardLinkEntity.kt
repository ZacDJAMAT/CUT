package com.saturne.cut.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Lien de casting réel entre une personne et un film ou une série : la personne figure parmi les 10 premiers rôles
 * de l'œuvre, l'a réalisée (film) ou créée (série). CineClap/02-regles/regles-combat.md section 5.
 * Généré par `tools/data_pipeline/apply_card_links.py` ; un seul lien par couple, quel que soit le crédit.
 */
@Entity(
    tableName = "card_links",
    primaryKeys = ["person_card_id", "work_card_id"],
    foreignKeys = [
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["person_card_id"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
        ForeignKey(
            entity = CardEntity::class,
            parentColumns = ["id"],
            childColumns = ["work_card_id"],
            onUpdate = ForeignKey.NO_ACTION,
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [Index(value = ["work_card_id"], name = "idx_card_links_work")],
)
data class CardLinkEntity(
    @ColumnInfo(name = "person_card_id") val personCardId: Int,
    @ColumnInfo(name = "work_card_id") val workCardId: Int,
)
