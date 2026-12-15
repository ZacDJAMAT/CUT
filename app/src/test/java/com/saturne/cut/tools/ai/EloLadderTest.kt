package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.deck.DeckGenerator
import com.saturne.cut.domain.deck.DeckRating
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.random.Random

/**
 * Lots 2 et 5 de plan-ia-boss.md, désactivé par défaut : `CINECLAP_AI_ELO=1` (CINECLAP_AI_PAIRS : 300, CINECLAP_AI_MAXLEVEL :
 * nombre de niveaux joués, CINECLAP_AI_SCALE : part du temps de recherche du niveau 5, 0,05). Tournoi complet des niveaux du jeu, sur des paires de decks de même note (à 10 Elo près chacun, notes de -100 à +100 Elo), toutes salles, les
 * decks et les camps échangés. Écrit `app/build/reports/cineclap-ai-elo.md` : l'Elo n'y mesure que le jeu.
 */
class EloLadderTest {
    @Test fun ladder() {
        assumeTrue("désactivé (CINECLAP_AI_ELO)", System.getenv("CINECLAP_AI_ELO") == "1")
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 300
        val seed = System.getenv("CINECLAP_AI_SEED")?.toLong() ?: 40_000L
        val decks = AiBenchDecks.load()
        // Les vrais niveaux du jeu ; la recherche du niveau 5 est ramenée à une fraction de son temps (CINECLAP_AI_SCALE) sur un fil
        val scale = System.getenv("CINECLAP_AI_SCALE")?.toDouble() ?: 0.05
        val levels = DifficultyLevel.entries.take(System.getenv("CINECLAP_AI_MAXLEVEL")?.toInt() ?: DifficultyLevel.entries.size)
        val equalDecks = { r: Random ->
            val target = r.nextDouble(-100.0, 100.0)
            val a = DeckGenerator.generateNear(decks.pool, target, 10.0, r, allowMythic = true)
            val b = DeckGenerator.generateNear(decks.pool, target, 10.0, r, allowMythic = true)
            decks.battleOf(a.map { it.id }) to decks.battleOf(b.map { it.id })
        }
        fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)
        val results = ArrayList<Matchup>()
        val out = StringBuilder("# Échelle Elo des niveaux actuels (lot 2)\n\n$pairs paires de decks de même note, 4 parties par paire.\n\n")
        out.appendLine("| Duel | Score du plus haut niveau | Écart Elo |")
        out.appendLine("|---|---|---|")
        for (hi in levels.indices) for (lo in 0 until hi) {
            val r = OracleBench.duel(decks, { levels[hi].ai(scale, 1) }, { levels[lo].ai(scale, 1) }, RealBattleConfig.WITH_ROOMS, pairs, seed, equalDecks)
            results += Matchup(hi, lo, r.score, r.games)
            out.appendLine("| ${hi + 1} contre ${lo + 1} | ${pct(r.score)} ± ${pct(r.margin)} | ${String.format(Locale.ROOT, "%+.0f", OracleBench.elo(r.score))} |")
        }
        val fit = EloFit.fit(levels.size, results)
        out.appendLine("\n| Niveau | Elo ajusté (niveau 1 = 1000) | Cible du plan |")
        out.appendLine("|---|---|---|")
        val targets = listOf(1000, 1110, 1220, 1330, 1470)
        for (i in levels.indices) out.appendLine("| ${i + 1} | ${String.format(Locale.ROOT, "%.0f", fit[i])} | ${targets[i]} |")
        File(BalancePool.reportsDir(), "cineclap-ai-elo.md").writeText(out.toString())
        println(out)
    }
}
