package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.stats.CardStatsPool
import com.saturne.cut.domain.battle.stats.FormulaConfig
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Génère les stats de combat de toute la base (CineClap/03-stats/calcul-stats.md) pour `tools/data_pipeline/apply_card_stats.py`,
 * qui les écrit dans `cut_database.db`. La formule Kotlin ([FormulaConfig], [CardStatsPool]) reste la seule source.
 * Désactivé par défaut : `CINECLAP_GENERATE_STATS=1 sh ./gradlew :app:testDebugUnitTest --tests '*CardStatsExportTest*'`
 * puis `python3 tools/data_pipeline/apply_card_stats.py`. Écrit `app/build/reports/card-stats.csv`.
 */
class CardStatsExportTest {
    @Test fun exportCardStats() {
        assumeTrue("export désactivé (CINECLAP_GENERATE_STATS)", System.getenv("CINECLAP_GENERATE_STATS") == "1")
        val formula = FormulaConfig()
        val rows = BalancePool.loadAllRows().map { it.source }
        val stats = CardStatsPool.compute(rows, formula)
        val out = File(BalancePool.reportsDir(), "card-stats.csv")
        out.printWriter().use { w ->
            w.println("id,cost,atk,pv,actor_bonus,director_bonus,atk_share,stats_version")
            for (r in rows) {
                val s = stats.getValue(r.dbId)
                val line = if (r.isPerson) {
                    listOf(r.dbId, s.cost, "", "", s.actorBonus, s.directorBonus, "", formula.statsVersion)
                } else {
                    listOf(r.dbId, s.cost, s.atk, s.pv, "", "", String.format(Locale.ROOT, "%.4f", s.share), formula.statsVersion)
                }
                w.println(line.joinToString(","))
            }
        }
        println("stats écrites : $out (${rows.size} cartes, version ${formula.statsVersion})")
    }
}
