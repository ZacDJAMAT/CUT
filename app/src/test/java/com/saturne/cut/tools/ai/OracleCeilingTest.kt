package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Lot 0 de plan-ia-boss.md, désactivé par défaut : `CINECLAP_AI_ORACLE=1` (CINECLAP_AI_PAIRS : 500).
 * Écrit `app/build/reports/cineclap-ai-oracle.md`. Mêmes decks des deux côtés (decks échangés), seul le jeu change.
 */
class OracleCeilingTest {
    @Test fun ceiling() {
        assumeTrue("plafond désactivé (CINECLAP_AI_ORACLE)", System.getenv("CINECLAP_AI_ORACLE") == "1")
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 500
        val seed = System.getenv("CINECLAP_AI_SEED")?.toLong() ?: 40_000L
        val decks = AiBenchDecks.load()
        val config = RealBattleConfig.WITH_ROOMS
        fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)
        fun row(label: String, r: DuelResult) =
            "| $label | ${pct(r.score)} ± ${pct(r.margin)} | ${String.format(Locale.ROOT, "%+.0f", OracleBench.elo(r.score))} |"
        val levels = DifficultyLevel.entries
        val out = StringBuilder("# Plafond de chance (lot 0)\n\n$pairs paires de decks, 4 parties par paire, mêmes decks des deux côtés.\n\n")
        out.appendLine("| Duel | Score du premier | Écart Elo |")
        out.appendLine("|---|---|---|")
        for (i in 1 until levels.size) {
            val r = OracleBench.duel(decks, { levels[i].legacyAi() }, { levels[i - 1].legacyAi() }, config, pairs, seed)
            out.appendLine(row("niveau ${i + 1} contre ${i} (référence)", r))
        }
        for (level in levels) {
            val known = OracleBench.duel(decks, { OracleAi.create(it, null) }, { level.legacyAi() }, config, pairs, seed)
            out.appendLine(row("oracle, main connue, contre niveau ${level.number}", known))
            val full = OracleBench.duel(decks, { s -> OracleAi.create(s, level.legacyAi()) }, { level.legacyAi() }, config, pairs, seed)
            out.appendLine(row("oracle, main et IA connues, contre niveau ${level.number}", full))
        }
        File(BalancePool.reportsDir(), "cineclap-ai-oracle.md").writeText(out.toString())
        println(out)
    }
}
