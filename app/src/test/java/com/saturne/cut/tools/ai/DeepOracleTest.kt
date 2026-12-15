package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Lot 0, version longue, désactivée par défaut : `CINECLAP_AI_DEEP=1`. Variables : CINECLAP_AI_PAIRS (60),
 * CINECLAP_AI_BUDGETS (parties simulées par tour, « 50,200,800 »), CINECLAP_AI_VS (niveaux adverses, « 5 »).
 * Écrit `app/build/reports/cineclap-ai-deep.md`, avec le temps de réflexion moyen par tour.
 */
class DeepOracleTest {
    @Test fun deepCeiling() {
        assumeTrue("désactivé (CINECLAP_AI_DEEP)", System.getenv("CINECLAP_AI_DEEP") == "1")
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 60
        val budgets = (System.getenv("CINECLAP_AI_BUDGETS") ?: "50,200,800").split(",").map { it.trim().toInt() }
        val versus = (System.getenv("CINECLAP_AI_VS") ?: "5").split(",").map { DifficultyLevel.of(it.trim().toInt()) }
        val decks = AiBenchDecks.load()
        val config = RealBattleConfig.WITH_ROOMS
        fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)
        val out = StringBuilder("# Plafond de chance, recherche sur plusieurs tours (lot 0)\n\n$pairs paires de decks, 4 parties par paire.\n\n")
        out.appendLine("| Adversaire | Parties simulées par tour | Score de l'oracle | Écart Elo | Temps de calcul par partie |")
        out.appendLine("|---|---|---|---|---|")
        for (level in versus) for (budget in budgets) {
            val t0 = System.nanoTime()
            val r = OracleBench.duel(decks, { s -> DeepOracleAi(s, level.legacyAi(), budget = budget) }, { level.legacyAi() }, config, pairs, 40_000L)
            val perGame = (System.nanoTime() - t0) / 1e9 * Runtime.getRuntime().availableProcessors() / r.games
            val line = "| niveau ${level.number} | $budget | ${pct(r.score)} ± ${pct(r.margin)} | ${String.format(Locale.ROOT, "%+.0f", OracleBench.elo(r.score))} | ${String.format(Locale.ROOT, "%.1f", perGame)} s (cœur) |"
            out.appendLine(line)
            println(line)
        }
        File(BalancePool.reportsDir(), "cineclap-ai-deep.md").writeText(out.toString())
    }
}
