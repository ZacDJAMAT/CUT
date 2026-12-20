package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.stats.CardSourceRow
import com.saturne.cut.domain.battle.stats.CardStatsFormula
import com.saturne.cut.domain.battle.stats.CardStatsPool
import com.saturne.cut.domain.battle.stats.FormulaConfig
import com.saturne.cut.domain.battle.stats.StatShape
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import java.io.File
import java.util.concurrent.TimeUnit

/** Ligne de la base utile à l'équilibrage (la simulation exclut les mythiques : leur capacité n'est pas modélisée). */
data class BalanceRow(val source: CardSourceRow, val releaseYear: Int?)

/**
 * Carte de la base avec ses stats calculées par la formule du jeu ([CardStatsPool], source unique).
 * Une personne a deux définitions, acteur et réalisateur, car la base ne distingue pas encore les deux.
 */
class PoolCard(
    val index: Int,
    val dbId: Int,
    val rarity: CardRarity,
    val cost: Int,
    /** Position (0 à 1) dans la bande de notoriété du coût. */
    val u: Double,
    /** Part d'ATK (curseur) des films ; 0,5 pour les personnes. */
    val share: Double,
    val decade: Int?,
    val film: FilmDef?,
    val actor: PersonDef?,
    val director: PersonDef?,
) {
    val isPerson: Boolean get() = film == null
    val shape: StatShape get() = CardStatsFormula.shapeOf(share)

    /** Tiers de la bande de notoriété : 0 bas, 1 milieu, 2 haut. */
    val bandTercile: Int get() = if (u < 1.0 / 3) 0 else if (u < 2.0 / 3) 1 else 2
}

/**
 * Synergies de la base (CineClap/02-regles/regles-combat.md section 5), par id de carte de la base : saga d'un film et liens de
 * casting d'une personne (ids des films et séries liés).
 */
class SynergyData(val sagaOf: Map<Int, Int>, val linksOf: Map<Int, Set<Int>>)

/**
 * Les cartes de la base, avec les stats d'une [FormulaConfig]. Sans [synergy], aucun film n'a de saga et aucune personne de lien
 * de casting : les mesures de référence de la formule restent inchangées.
 */
class BalancePool(val rows: List<BalanceRow>, val formula: FormulaConfig, val synergy: SynergyData? = null) {
    val cards: List<PoolCard>

    init {
        val stats = CardStatsPool.compute(rows.map { it.source }, formula)
        cards = rows.mapIndexed { i, row ->
            val r = row.source
            val s = stats.getValue(r.dbId)
            val rarity = CardRarity.entries[r.rarityId - 1]
            val decade = row.releaseYear?.let { it / 10 * 10 }
            if (r.isPerson) {
                val links = synergy?.linksOf?.get(r.dbId).orEmpty().mapTo(HashSet()) { "f$it" }
                PoolCard(
                    i, r.dbId, rarity, s.cost, s.position, 0.5, decade, null,
                    PersonDef("a${r.dbId}", "a${r.dbId}", rarity, s.cost, CardKind.ACTOR, s.actorBonus, links),
                    PersonDef("d${r.dbId}", "d${r.dbId}", rarity, s.cost, CardKind.DIRECTOR, s.directorBonus, links),
                )
            } else {
                val kind = if (r.mediaType == 0) CardKind.MOVIE else CardKind.SERIES
                PoolCard(
                    i, r.dbId, rarity, s.cost, s.position, s.share, decade,
                    FilmDef("f${r.dbId}", "f${r.dbId}", rarity, s.cost, kind, s.atk, s.pv, synergy?.sagaOf?.get(r.dbId)), null, null,
                )
            }
        }
    }

    /** Index de pool d'une définition de ce pool (id = préfixe + id de la base). */
    private val byDbId: Map<Int, Int> = cards.associate { it.dbId to it.index }

    fun indexOf(defId: String): Int = byDbId.getValue(defId.substring(1).toInt())

    /** Comme [indexOf], null si la carte n'est pas dans le pool (mythique, par exemple). */
    fun indexOfOrNull(defId: String): Int? = byDbId[defId.substring(1).toInt()]

    private val costCache = java.util.concurrent.ConcurrentHashMap<Pair<Boolean, Int>, IntArray>()

    /** Coûts de toutes les cartes (personnes ou films) de coût <= [maxCost] : tirer dedans suit la courbe naturelle de la base. */
    fun costsOf(person: Boolean, maxCost: Int): IntArray = costCache.getOrPut(person to maxCost) {
        cards.filter { it.isPerson == person && it.cost <= maxCost }.map { it.cost }.toIntArray()
    }

    companion object {
        /** Dossier des rapports (module app, comme les autres outils de test). */
        fun reportsDir(): File = File(System.getProperty("user.dir"), "build/reports").also { it.mkdirs() }

        private fun database(): File = File(System.getProperty("user.dir"), "src/main/assets/databases/cut_database.db")

        /**
         * Lit la base embarquée. L'export CSV est (re)créé avec la commande `sqlite3` (variable CINECLAP_SQLITE pour
         * un autre chemin) quand il manque ou qu'il est plus ancien que la base.
         */
        fun loadRows(): List<BalanceRow> =
            queryCsv(
                "balance-cards.csv",
                "SELECT id, media_type, rarity_id, notoriety_score, vote_average, vote_count, release_year " +
                    "FROM cards WHERE rarity_id < 5 ORDER BY id",
            ).map { parse(it) }

        /** Comme [loadRows], mythiques comprises : pour l'export des stats et leur vérification, pas pour la simulation. */
        fun loadAllRows(): List<BalanceRow> =
            queryCsv(
                "balance-all-cards.csv",
                "SELECT id, media_type, rarity_id, notoriety_score, vote_average, vote_count, release_year " +
                    "FROM cards ORDER BY id",
            ).map { parse(it) }

        /** Saga des films et liens de casting des personnes écrits dans la base (colonnes et table de la version 4). */
        fun loadSynergyData(): SynergyData {
            val sagas = queryCsv("balance-sagas.csv", "SELECT id, saga_id FROM cards WHERE saga_id IS NOT NULL ORDER BY id")
                .associate { line -> line.split(',').let { it[0].toInt() to it[1].toInt() } }
            val links = HashMap<Int, MutableSet<Int>>()
            queryCsv("balance-links.csv", "SELECT person_card_id, work_card_id FROM card_links ORDER BY person_card_id, work_card_id")
                .forEach { line -> line.split(',').let { links.getOrPut(it[0].toInt()) { HashSet() } += it[1].toInt() } }
            return SynergyData(sagas, links)
        }

        /** Stats de combat écrites dans la base (colonnes de la version 2), par id de carte ; vides pour les mythiques. */
        class StoredStats(
            val cost: Int?, val atk: Int?, val pv: Int?, val actorBonus: Int?, val directorBonus: Int?, val atkShare: Double?, val version: Int?,
        )

        fun loadStoredStats(): Map<Int, StoredStats> =
            queryCsv(
                "balance-stored-stats.csv",
                "SELECT id, cost, atk, pv, actor_bonus, director_bonus, atk_share, stats_version FROM cards ORDER BY id",
            ).associate { line ->
                val f = line.split(',')
                f[0].toInt() to StoredStats(
                    f[1].toIntOrNull(), f[2].toIntOrNull(), f[3].toIntOrNull(), f[4].toIntOrNull(), f[5].toIntOrNull(),
                    f[6].toDoubleOrNull(), f[7].toIntOrNull(),
                )
            }

        /** Lignes CSV du résultat de [sql] sur la base embarquée, mises en cache dans [fileName] tant que la base ne change pas. */
        internal fun queryCsv(fileName: String, sql: String): List<String> {
            val db = database()
            check(db.exists()) { "base absente : $db" }
            val export = File(reportsDir(), fileName)
            if (!export.exists() || export.lastModified() < db.lastModified()) exportDatabase(db, export, sql)
            return export.readLines().filter { it.isNotBlank() }
        }

        /** Export écrit à côté puis renommé : un échec (sqlite3 absent) ne laisse pas un cache vide plus récent que la base. */
        private fun exportDatabase(db: File, out: File, query: String) {
            val partial = File(out.parentFile, "${out.name}.part")
            try {
                val process = ProcessBuilder(sqliteCommand(), "-readonly", "-csv", db.absolutePath, query)
                    .redirectOutput(partial)
                    .redirectErrorStream(false)
                    .start()
                check(process.waitFor(2, TimeUnit.MINUTES) && process.exitValue() == 0) {
                    "export sqlite3 impossible : ${process.errorStream.bufferedReader().readText()}"
                }
                out.delete()
                check(partial.renameTo(out)) { "export non écrit : $out" }
            } finally {
                partial.delete()
            }
        }

        /**
         * Commande sqlite3 : CINECLAP_SQLITE, sinon celle des platform-tools du SDK Android (`sdk.dir` lu dans
         * local.properties, ou ANDROID_HOME), sinon `sqlite3` du PATH.
         */
        internal fun sqliteCommand(): String {
            System.getenv("CINECLAP_SQLITE")?.let { return it }
            val properties = File(File(System.getProperty("user.dir")).parentFile, "local.properties")
            val sdkDir = properties.takeIf { it.exists() }?.readLines()
                ?.firstOrNull { it.startsWith("sdk.dir=") }?.substringAfter('=')
                ?.replace("\\:", ":")?.replace("\\\\", "\\")
                ?: System.getenv("ANDROID_HOME")
                ?: return "sqlite3"
            return listOf("sqlite3.exe", "sqlite3").map { File(sdkDir, "platform-tools/$it") }
                .firstOrNull { it.isFile }?.absolutePath ?: "sqlite3"
        }

        private fun parse(line: String): BalanceRow {
            val f = line.split(',')
            val source = CardSourceRow(
                dbId = f[0].toInt(),
                mediaType = f[1].toInt(),
                rarityId = f[2].toInt(),
                notoriety = f[3].toDouble(),
                voteAverage = f[4].toDoubleOrNull() ?: 0.0,
                voteCount = f[5].toDoubleOrNull() ?: 0.0,
            )
            return BalanceRow(source, f.getOrNull(6)?.toIntOrNull())
        }
    }
}
