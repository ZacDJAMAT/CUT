package com.saturne.cut.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base pré-packagée générée par `tools/data_pipeline/build_cut_database.py`.
 * `version` doit être égal à `PRAGMA user_version` du fichier asset (le pipeline le lit dans le
 * schéma exporté par Room, `app/schemas/`).
 */
@Database(entities = [CardEntity::class, RarityEntity::class], version = 2, exportSchema = true)
abstract class CutDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao

    companion object {
        const val ASSET_PATH = "databases/cut_database.db"

        fun create(context: Context): CutDatabase =
            Room.databaseBuilder(context.applicationContext, CutDatabase::class.java, "cut_database.db")
                .createFromAsset(ASSET_PATH)
                // Catalogue en lecture seule (les collections sont dans UserDatabase) : si la version de l'asset change,
                // Room recopie simplement l'asset au lieu de migrer.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
