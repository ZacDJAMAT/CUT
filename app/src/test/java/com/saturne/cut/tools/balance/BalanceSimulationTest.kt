package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.stats.FormulaConfig
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Simulation d'équilibrage sur toute la base (étape 2 du plan d'équilibrage, journal du 2026-11-17).
 * Désactivée par défaut. Lancer par exemple :
 * `CINECLAP_BALANCE=all ./gradlew :app:testDebugUnitTest --tests '*BalanceSimulationTest*'`
 * Parties : ai (calibrage des IA), close (parties serrées), styles (decks types), compo (acteurs contre réalisateurs),
 * structures (structures de deck imposées).
 * CINECLAP_BALANCE_PAIRS : paires de decks par confrontation (300) ; CINECLAP_BALANCE_SEEDS : parties par camp et par paire (5).
 * Écrit `app/build/reports/cineclap-balance.md`.
 */
class BalanceSimulationTest {
    private val smart: BattleAi = SmartAi()
    private val greedy: BattleAi = GreedyAi()

    private val palier1 = TemplateSource("palier 1 (coût <= 3)", 3, naturalCurve = true)
    private val palier2 = TemplateSource("palier 2 (coût <= 4)", 4, naturalCurve = true)
    private val palier3 = TemplateSource("palier 3 (coût <= 5)", 5, naturalCurve = true)
    private val uniform = TemplateSource("courbe uniforme 1-5", 5, naturalCurve = false)

    @Test fun runBalance() {
        val parts = System.getenv("CINECLAP_BALANCE")?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
        assumeTrue("simulation désactivée (CINECLAP_BALANCE)", parts.isNotEmpty())
        val all = "all" in parts
        val pairs = System.getenv("CINECLAP_BALANCE_PAIRS")?.toInt() ?: 300
        val seeds = System.getenv("CINECLAP_BALANCE_SEEDS")?.toInt() ?: 5
        val pool = BalancePool(BalancePool.loadRows(), FormulaConfig())
        val report = StringBuilder()
        report.appendLine("# Simulation d'équilibrage CinéClap")
        report.appendLine()
        report.appendLine("Formule : `${pool.formula}`")
        report.appendLine()
        report.appendLine("Cartes : ${pool.cards.count { !it.isPerson }} films et séries, ${pool.cards.count { it.isPerson }} personnes (mythiques exclues). " +
            "Salles neutres. $pairs paires de decks par confrontation, $seeds parties par camp et par paire.")
        report.appendLine()
        BalanceRunner(pool).use { runner ->
            if (all || "ai" in parts) report.append(aiSection(runner, pairs, seeds))
            if (all || "close" in parts) report.append(closeSection(runner, pairs, seeds))
            if (all || "styles" in parts) report.append(stylesSection(runner, pairs, seeds))
            if (all || "compo" in parts) report.append(compositionSection(runner, pairs, seeds))
            if (all || "structures" in parts) report.append(structuresSection(runner, pairs, seeds))
        }
        val out = File(BalancePool.reportsDir(), "cineclap-balance.md")
        out.writeText(report.toString())
        println("rapport écrit : $out")
    }

    /**
     * Réglages de la formule. Lancer avec CINECLAP_TUNE=grid (grille) ou CINECLAP_TUNE=final (finalistes),
     * CINECLAP_BALANCE_PAIRS / _SEEDS pour la précision.
     * Écrit `app/build/reports/cineclap-balance-tune.md`.
     */
    @Test fun runTuning() {
        val mode = System.getenv("CINECLAP_TUNE")
        assumeTrue("réglage désactivé (CINECLAP_TUNE=grid ou final)", mode == "grid" || mode == "final")
        val pairs = System.getenv("CINECLAP_BALANCE_PAIRS")?.toInt() ?: 150
        val seeds = System.getenv("CINECLAP_BALANCE_SEEDS")?.toInt() ?: 3
        val tuning = BalanceTuning(BalancePool.loadRows(), smart, pairs, seeds)
        val current = tuning.measure(FormulaConfig())
        val scores = (if (mode == "grid") tuning.grid() else tuning.finalists()).map { tuning.measure(it) }
        val text = buildString {
            appendLine("# Réglage de la formule")
            appendLine()
            appendLine("$pairs paires x $seeds parties par camp et par mesure, tactique contre tactique, salles neutres.")
            appendLine()
            appendLine("## Réglage actuel")
            appendLine()
            append(tuning.report(listOf(current)))
            appendLine()
            appendLine("## ${if (mode == "grid") "Meilleurs réglages" else "Finalistes"} (${scores.size} essayés)")
            appendLine()
            append(tuning.report(scores, top = 25))
        }
        val out = File(BalancePool.reportsDir(), "cineclap-balance-tune.md")
        out.writeText(text)
        println("réglage écrit : $out")
    }

    private fun mirror(name: String, src: TemplateSource, ai1: BattleAi, ai2: BattleAi, pairs: Int, seeds: Int) =
        Matchup(name, src, DeckStyle.ANY, DeckStyle.ANY, ai1, ai2, pairs, seeds)

    /** Une IA plus forte doit gagner nettement à decks de même courbe : sinon les mesures suivantes mesurent l'IA, pas les cartes. */
    private fun aiSection(runner: BalanceRunner, pairs: Int, seeds: Int): String = buildString {
        appendLine("## A. Calibrage des IA (palier 3, decks de même courbe et même composition)")
        appendLine()
        val results = listOf(
            mirror("tactique contre gloutonne", palier3, smart, greedy, pairs, seeds),
            mirror("tactique contre aléatoire", palier3, smart, RandomAi, pairs, seeds),
            mirror("gloutonne contre aléatoire", palier3, greedy, RandomAi, pairs, seeds),
        ).map { runner.run(it) }
        append(BalanceReport.table(results))
        appendLine()
    }

    /** Objectif : decks de même courbe et même composition -> parties serrées, le favori perd encore souvent. */
    private fun closeSection(runner: BalanceRunner, pairs: Int, seeds: Int): String = buildString {
        appendLine("## B. Parties serrées (tactique contre tactique, même courbe et même composition)")
        appendLine()
        appendLine("Cible : 45-55 % de victoires, le favori de chaque paire perd encore 35 à 40 % de ses parties.")
        appendLine()
        val results = listOf(palier1, palier2, palier3, uniform).map { runner.run(mirror(it.label, it, smart, smart, pairs, seeds)) }
        append(BalanceReport.table(results))
        appendLine()
        for (r in results.filter { it.matchup.templates === palier3 || it.matchup.templates === uniform }) {
            appendLine("### Catégories de cartes : ${r.matchup.name}")
            appendLine()
            append(BalanceReport.categories(r))
        }
    }

    /** Objectif : pas de deck type au-dessus d'environ 55 % contre l'ensemble des autres. */
    private fun stylesSection(runner: BalanceRunner, pairs: Int, seeds: Int): String = buildString {
        val styles = DeckStyle.entries.toList()
        appendLine("## C. Decks types (tactique contre tactique, même gabarit, courbe uniforme 1-5)")
        appendLine()
        appendLine("Le style ne choisit que les cartes à coût égal. Cible : aucune moyenne au-dessus d'environ 55 %.")
        appendLine()
        val rates = HashMap<Pair<Int, Int>, Double>()
        val results = ArrayList<MatchupResult>()
        for (i in styles.indices) for (j in i + 1 until styles.size) {
            val m = Matchup("${styles[i].label} contre ${styles[j].label}", uniform, styles[i], styles[j], smart, smart, pairs, seeds)
            val r = runner.run(m)
            results += r
            rates[i to j] = r.winRate1
            rates[j to i] = 1 - r.winRate1
        }
        append(BalanceReport.matrix(styles.map { it.label }) { i, j -> rates[i to j] })
        appendLine()
        append(BalanceReport.table(results))
        appendLine()
    }

    /** Composition de 4 personnes : un deck de 4 acteurs contre un deck de 4 réalisateurs, même courbe. */
    private fun compositionSection(runner: BalanceRunner, pairs: Int, seeds: Int): String = buildString {
        appendLine("## D. Composition (tactique contre tactique, palier 3, 4 personnes)")
        appendLine()
        val result = runner.run(
            Matchup(
                "4 acteurs contre 4 réalisateurs (même courbe)", palier3, DeckStyle.ANY, DeckStyle.ANY, smart, smart, pairs, seeds,
                template1 = { t, _ -> t.allActors() },
                template2 = { t, _ -> t.allDirectors() },
            ),
        )
        append(BalanceReport.table(listOf(result)))
        appendLine()
    }

    /**
     * Structures de deck candidates (8 films + 4 personnes dont 2 acteurs et 2 réalisateurs), à coût total égal :
     * 20 pour les films et 8 pour les personnes. Objectif : aucune structure imbattable, des écarts modérés.
     */
    private fun structuresSection(runner: BalanceRunner, pairs: Int, seeds: Int): String = buildString {
        val persons = listOf(1, 3) to listOf(2, 2)
        fun deck(films: List<Int>) = DeckTemplate(films, persons.first, persons.second)
        val structures = listOf(
            "étalée (1 à 4)" to deck(listOf(1, 1, 2, 2, 3, 3, 4, 4)),
            "plate (2 et 3)" to deck(listOf(2, 2, 2, 2, 3, 3, 3, 3)),
            "extrêmes (1 et 5)" to deck(listOf(1, 1, 1, 1, 3, 3, 5, 5)),
            "lourde (une carte de 4 et de 5, le reste petit)" to deck(listOf(1, 1, 1, 2, 2, 4, 4, 5)),
        )
        appendLine("## E. Structures de deck imposées (tactique contre tactique, cartes tirées au hasard à coût donné)")
        appendLine()
        appendLine("Coûts des films : " + structures.joinToString(" ; ") { (n, t) -> "$n = ${t.filmCosts.joinToString("-")}" })
        appendLine()
        appendLine("Personnes : acteurs de coût ${persons.first.joinToString("-")}, réalisateurs de coût ${persons.second.joinToString("-")}. Taux de victoire de la ligne contre la colonne.")
        appendLine()
        val rates = HashMap<Pair<Int, Int>, Double>()
        val results = ArrayList<MatchupResult>()
        for (i in structures.indices) for (j in i + 1 until structures.size) {
            val m = Matchup(
                "${structures[i].first} contre ${structures[j].first}", palier3, DeckStyle.ANY, DeckStyle.ANY, smart, smart, pairs, seeds,
                template1 = { _, _ -> structures[i].second }, template2 = { _, _ -> structures[j].second },
            )
            val r = runner.run(m)
            results += r
            rates[i to j] = r.winRate1
            rates[j to i] = 1 - r.winRate1
        }
        append(BalanceReport.matrix(structures.map { it.first }) { i, j -> rates[i to j] })
        appendLine()
        append(BalanceReport.table(results))
        appendLine()
    }
}
