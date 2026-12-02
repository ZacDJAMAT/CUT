package com.saturne.cut.data.local.user

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [CollectedCardEntity::class], version = 3, exportSchema = false)
abstract class UserDatabase : RoomDatabase() {
    abstract fun collectionDao(): CollectionDao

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
                db.execSQL("ALTER TABLE collected_cards ADD COLUMN local_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE collected_cards ADD COLUMN dirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE collected_cards SET local_count = count, dirty = 1")
            }
        }

        fun getDatabase(context: Context): UserDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java,
                    "user_collection_database"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
