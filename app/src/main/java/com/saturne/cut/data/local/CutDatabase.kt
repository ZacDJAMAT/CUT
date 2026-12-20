package com.saturne.cut.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Base pré-packagée générée par `tools/data_pipeline/build_cut_database.py`.
 * `version` doit être égal à `PRAGMA user_version` du fichier asset (le pipeline le lit dans le
 * schéma exporté par Room, `app/schemas/`).
 *
 * Version 2 : colonnes de stats de combat (`cost`, `atk`, `pv`, ...). La base ne contient que du catalogue
 * en lecture seule (la collection du joueur est dans `UserDatabase`) : à la montée de version, Room la recopie
 * depuis l'asset au lieu de migrer.
 * Version 3 : stats des mythiques (le schéma ne change pas, la version monte pour que les installations existantes
 * recopient l'asset).
 * Version 4 : saga (`saga_id`, `saga_name`), spécialité des personnes (`person_role`) et table des liens de casting `card_links`.
 * Version 5 : détails d'ouverture de pack lus en local (`release_date`, `genres`, `birth_date`, `death_date`, `birth_place`),
 * remplis par `tools/data_pipeline/enrich_card_details.py`.
 * Version 6 : Psychose, Parasite et Boyhood moins chères (le schéma ne change pas, la version monte pour que les installations
 * existantes recopient l'asset).
 */
@Database(entities = [CardEntity::class, RarityEntity::class, CardLinkEntity::class], version = CutDatabase.CATALOG_VERSION, exportSchema = true)
abstract class CutDatabase : RoomDatabase() {
    abstract fun cardDao(): CardDao

    companion object {
        /**
         * Version du catalogue : celle de la base (`version` ci-dessus). Deux appareils ne jouent en ligne ensemble que
         * s'ils ont la même, puisque chacun reconstruit les deux decks à partir des stats de sa propre base.
         */
        const val CATALOG_VERSION = 6

        const val ASSET_PATH = "databases/cut_database.db"

        fun create(context: Context): CutDatabase =
            Room.databaseBuilder(context.applicationContext, CutDatabase::class.java, "cut_database.db")
                .createFromAsset(ASSET_PATH)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
