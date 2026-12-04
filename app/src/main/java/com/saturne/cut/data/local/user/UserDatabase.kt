package com.saturne.cut.data.local.user

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [CollectedCardEntity::class, DeckEntity::class], version = 4, exportSchema = false)
abstract class UserDatabase : RoomDatabase() {
    abstract fun collectionDao(): CollectionDao
    abstract fun deckDao(): DeckDao

    companion object {
        @Volatile
        private var INSTANCE: UserDatabase? = null

        /** v1 -> v2 : ajoute l'année de sortie (tri par année dans la collection). */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE collected_cards ADD COLUMN release_year INTEGER")
            }
        }

        /**
         * v2 -> v3 : état de synchronisation avec le compte. Toute la collection existante est
         * une collection invitée : sa part locale est son total, à envoyer à la première connexion.
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addSyncColumns(db)
            }
        }

        /**
         * v3 -> v4 : les decks du joueur. Des builds de développement ont connu une autre version 3, avec la table des decks
         * mais sans les colonnes de synchronisation : elles sont ajoutées ici si elles manquent.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                if (!hasColumn(db, "collected_cards", "local_count")) addSyncColumns(db)
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `decks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`card_ids` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `is_active` INTEGER NOT NULL)"
                )
            }
        }

        private fun addSyncColumns(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE collected_cards ADD COLUMN local_count INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE collected_cards ADD COLUMN dirty INTEGER NOT NULL DEFAULT 0")
            db.execSQL("UPDATE collected_cards SET local_count = count, dirty = 1")
        }

        private fun hasColumn(db: SupportSQLiteDatabase, table: String, column: String): Boolean =
            db.query("PRAGMA table_info(`$table`)").use { cursor ->
                val name = cursor.getColumnIndexOrThrow("name")
                generateSequence { if (cursor.moveToNext()) cursor.getString(name) else null }.any { it == column }
            }

        fun getDatabase(context: Context): UserDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java,
                    "user_collection_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
