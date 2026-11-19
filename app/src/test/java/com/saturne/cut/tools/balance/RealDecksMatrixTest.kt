package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationSpec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Tournoi des 5 decks d'équilibrage de [RealDecks.all] (ceux que le joueur choisit avec le bouton « Deck »).
 * Désactivé par défaut : `CINECLAP_DECKS=1 sh ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*RealDecksMatrixTest*'`
 * (CINECLAP_GAMES = graines par couple, 1 000 par défaut ; chaque graine est jouée deux fois, camps échangés).
 * Écrit `app/build/reports/cineclap-decks-matrix.md`. Objectif (calcul-stats.md « Objectifs mesurables ») : tous les
 * couples entre 40 et 60 %, aucun deck au-dessus de 55 % de moyenne.
 */
class RealDecksMatrixTest {
    private fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)

    private companion object {
        /** Graines distinctes de celles de `DeckSearchTest` (1 000 et suivantes) : mesure sur des parties que la recherche n'a pas vues. */
        const val BASE_SEED = 777_000L
    }

    private class Tournament(val label: String, val rates: Array<DoubleArray>)

    private fun tournament(label: String, ai: BattleAi, config: BattleConfig, decks: List<NamedDeck>, games: Int): Tournament {
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        try {
            val jobs = decks.indices.flatMap { i -> (i + 1 until decks.size).map { j -> Triple(i, j, pool.submit<Double> {
                BatchSimulator.run(SimulationSpec(games, BASE_SEED, decks[i].cards, decks[j].cards, ai, ai, config, mirror = true)).winRate1
            }) } }
            val rates = Array(decks.size) { DoubleArray(decks.size) { Double.NaN } }
            for ((i, j, f) in jobs) { rates[i][j] = f.get(); rates[j][i] = 1 - rates[i][j] }
            return Tournament(label, rates)
        } finally {
            pool.shutdown()
        }
    }

    @Test fun tournament() {
        assumeTrue("tournoi désactivé (CINECLAP_DECKS)", System.getenv("CINECLAP_DECKS") == "1")
        val games = System.getenv("CINECLAP_GAMES")?.toInt() ?: 1_000
        val decks = RealDecks.all
        val runs = listOf(
            tournament("IA tactique, salles neutres", SmartAi(), BattleConfig(), decks, games),
            tournament("IA tactique, salles à effet (comme dans l'app)", SmartAi(), RealBattleConfig.WITH_ROOMS, decks, games),
            tournament("IA gloutonne, salles à effet (l'adversaire de l'app)", GreedyAi(), RealBattleConfig.WITH_ROOMS, decks, games),
        )
        val out = StringBuilder("# Tournoi des 5 decks d'équilibrage\n\n${games * 2} parties par couple.\n\n")
        out.appendLine("## Decks\n")
        out.appendLine("| Deck | Coût total | Films : ATK / PV totaux | Bonus acteurs / réalisateurs |")
        out.appendLine("|---|---|---|---|")
        for (d in decks) {
            val films = d.cards.filterIsInstance<FilmDef>()
            val people = d.cards.filterIsInstance<PersonDef>()
            val actors = people.filter { it.kind.name == "ACTOR" }.sumOf { it.bonus }
            val directors = people.filter { it.kind.name == "DIRECTOR" }.sumOf { it.bonus }
            out.appendLine("| ${d.name} | ${d.cards.sumOf { it.cost }} | ${films.sumOf { it.atk }} / ${films.sumOf { it.pv }} | +$actors ATK / +$directors PV |")
        }
        out.appendLine()
        for (t in runs) {
            out.appendLine("## ${t.label}\n")
            out.appendLine("Taux de victoire de la ligne contre la colonne.\n")
            out.appendLine("| Ligne \\ colonne | " + decks.joinToString(" | ") { it.name } + " | moyenne |")
            out.appendLine("|---|" + "---|".repeat(decks.size + 1))
            for (i in decks.indices) {
                val others = decks.indices.filter { it != i }.map { t.rates[i][it] }
                out.appendLine("| ${decks[i].name} | " + decks.indices.joinToString(" | ") { j -> if (i == j) "-" else pct(t.rates[i][j]) } + " | ${pct(others.average())} |")
            }
            out.appendLine()
        }
        val file = File(BalancePool.reportsDir(), "cineclap-decks-matrix.md")
        file.writeText(out.toString())
        println(out)
    }
}
