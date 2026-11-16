package com.saturne.cut.tools.formula

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Analyse de la formule de calcul-stats.md (hors moteur). Désactivée par défaut : lancer avec
 * CINECLAP_ANALYSIS=main,sens,arch,card (et CINECLAP_GAMES = parties par bloc de graines).
 * Elle lit app/build/reports/cards-export.csv (export de la base réelle) et écrit des fragments Markdown.
 */
class FormulaAnalysisTest {
    @Test fun runAnalysis() {
        val parts = System.getenv("CINECLAP_ANALYSIS")?.split(',')?.map { it.trim() }.orEmpty()
        assumeTrue("analyse désactivée (CINECLAP_ANALYSIS)", parts.isNotEmpty())
        val raws = Suite.loadRaws()
        assumeTrue("export de la base absent", raws != null)
        val perBlock = System.getenv("CINECLAP_GAMES")?.toInt() ?: 5_000
        val cat = Catalog(raws!!, FormulaParams())
        for (part in parts) {
            val started = System.currentTimeMillis()
            val text = when (part) {
                "main" -> Suite.main(cat, perBlock)
                "round" -> Suite.rounding(cat)
                "sens" -> Suite.sensitivity(raws, perBlock)
                "arch" -> Suite.archetypes(cat, perBlock)
                "card" -> Suite.perCard(cat, perBlock)
                "fix" -> FixSuite.run(raws, perBlock)
                else -> if (part.startsWith("tune:")) TuneSuite.run(raws, part.removePrefix("tune:"), perBlock) else error("partie inconnue $part")
            }
            File(Suite.reportsDir(), "cineclap-formule-data-${part.replace(':', '-')}.md").writeText(text)
            println("partie $part terminée en ${(System.currentTimeMillis() - started) / 1000} s")
        }
    }
}
