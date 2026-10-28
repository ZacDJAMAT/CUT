package com.saturne.cut.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** Table de consultation statique (1=Commune … 5=Mythique) générée par tools/data_pipeline. */
@Entity(tableName = "rarities")
data class RarityEntity(
    @PrimaryKey val id: Int,
    val code: String,
    @ColumnInfo(name = "drop_weight") val dropWeight: Double,
)
