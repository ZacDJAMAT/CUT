package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.fixtures.RealCardCatalog
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Régénère `RealCardStats.kt` depuis l'export de la base. Désactivé par défaut : lancer avec CINECLAP_GENERATE_REAL=1
 * (écrit le fichier source) puis relire le diff. Sans la variable, le test ne fait rien.
 */
class RealCardStatsGeneratorTest {
    @Test fun regenerateStoredStats() {
        assumeTrue("génération désactivée (CINECLAP_GENERATE_REAL)", System.getenv("CINECLAP_GENERATE_REAL") == "1")
        val rows = RealStatsTool.loadRows()
        assumeTrue("export de la base absent", rows != null)
        val stats = RealStatsTool.compute(rows!!)
        val body = RealCardCatalog.sources.joinToString("\n") { s ->
            val e = RealStatsTool.expected(s, requireNotNull(stats[s.dbId]) { "dbId ${s.dbId} absent de l'export (${s.id})" })
            "        \"${s.id}\" to StoredStats(cost = ${e[0]}, atk = ${e[1]}, pv = ${e[2]}, bonus = ${e[3]}),"
        }
        val target = File(System.getProperty("user.dir"), "src/main/java/com/saturne/cut/domain/battle/fixtures/RealCardStats.kt")
        val text = target.readText()
        val start = text.indexOf("mapOf(\n") + "mapOf(\n".length
        val end = text.indexOf("    )\n}", start)
        target.writeText(text.substring(0, start) + body + "\n" + text.substring(end))
        println("RealCardStats.kt régénéré (${RealCardCatalog.sources.size} cartes)")
    }
}
