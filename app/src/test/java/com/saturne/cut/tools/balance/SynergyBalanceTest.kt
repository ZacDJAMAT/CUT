package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.SagaValues
import com.saturne.cut.domain.battle.stats.FormulaConfig
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Simulation des bonus de saga et de casting (CineClap/02-regles/regles-combat.md section 5, calcul-stats.md « Ordre de l'équilibrage »).
 * Chaque confrontation oppose un deck avec synergies à son jumeau sans synergie (même courbe de coûts, même composition, autres
 * cartes tirées parmi les films sans saga). Salles neutres, IA tactique contre tactique, palier 3 (coût <= 5), mythiques exclues.
 * Désactivée par défaut : `CINECLAP_BALANCE_SYNERGY=1 sh ./gradlew :app:testDebugUnitTest --tests '*SynergyBalanceTest*'`
 * CINECLAP_BALANCE_PAIRS : paires de decks par confrontation (300) ; CINECLAP_BALANCE_SEEDS : parties par camp et par paire (5).
 * Écrit `app/build/reports/cineclap-balance-synergy.md`.
 */
class SynergyBalanceTest {
    private val smart = SmartAi()
    private val source = TemplateSource("palier 3 (coût <= 5)", 5, naturalCurve = true)

    @Test fun runSynergyBalance() {
        assumeTrue("simulation désactivée (CINECLAP_BALANCE_SYNERGY)", System.getenv("CINECLAP_BALANCE_SYNERGY") != null)
        val pairs = System.getenv("CINECLAP_BALANCE_PAIRS")?.toInt() ?: 300
        val seeds = System.getenv("CINECLAP_BALANCE_SEEDS")?.toInt() ?: 5
        val loaded = runCatching { BalancePool.loadRows() to BalancePool.loadSynergyData() }.getOrNull()
        assumeTrue("base inaccessible (sqlite3 absent ?)", loaded != null)
        val pool = BalancePool(loaded!!.first, FormulaConfig(), loaded.second)
        val decks = SynergyDecks(pool)

        fun matchup(
            name: String, sagas: List<Int> = emptyList(), links: Int = 0, minSagaCost: Int = 1, config: BattleConfig = BattleConfig(),
        ) = Matchup(
            name, source, DeckStyle.ANY, DeckStyle.ANY, smart, smart, pairs, seeds, config = config,
            decks = { template, rng -> decks.build(template, rng, sagas, links, minSagaCost).let { it.synergy to it.baseline } },
        )

        val report = StringBuilder()
        report.appendLine("# Simulation des synergies (saga et casting)")
        report.appendLine()
        report.appendLine("Table de saga : ${BattleConfig().sagaValues}. $pairs paires de decks par confrontation, $seeds parties par camp et par paire.")
        report.appendLine("Cibles provisoires (journal du 2026-11-18) : une paire de saga 52 à 55 %, un trio au plus 58 %, 4 liens au plus 60 %, deck tout-synergie au plus 58 %.")
        report.appendLine()
        BalanceRunner(pool).use { runner ->
            fun section(title: String, matchups: List<Matchup>) {
                val results = matchups.map { runner.run(it) }
                report.appendLine("## $title").appendLine()
                report.appendLine(BalanceReport.synergyTable(results))
                report.appendLine(BalanceReport.table(results)).appendLine()
            }
            section(
                "A. Saga (même salle, table du jeu)",
                listOf(
                    matchup("saga : une paire", sagas = listOf(2)),
                    matchup("saga : un trio", sagas = listOf(3)),
                    matchup("saga : deux paires", sagas = listOf(2, 2)),
                    matchup("saga chère (coût >= 4) : une paire", sagas = listOf(2), minSagaCost = 4),
                    matchup("saga bon marché (coût <= 3) : une paire", sagas = listOf(2), minSagaCost = 1),
                ),
            )
            section(
                "B. Casting (acteur ou réalisateur lié à un film du deck)",
                listOf(
                    matchup("casting : 1 lien", links = 1),
                    matchup("casting : 2 liens", links = 2),
                    matchup("casting : 4 liens", links = 4),
                ),
            )
            section(
                "C. Deck tout-synergie (un trio, une paire, 3 liens : les 8 films du deck)",
                listOf(matchup("trio + paire + 3 liens", sagas = listOf(3, 2), links = 3)),
            )
            val noBonus = BattleConfig(sagaValues = SagaValues(maxPartners = 0))
            section(
                "Contrôle : les mêmes decks sans aucun bonus de saga (mesure le biais de sélection des cartes de saga)",
                listOf(
                    matchup("contrôle : une paire, sans bonus", sagas = listOf(2), config = noBonus),
                    matchup("contrôle : un trio, sans bonus", sagas = listOf(3), config = noBonus),
                    matchup("contrôle : une paire chère (coût >= 4), sans bonus", sagas = listOf(2), minSagaCost = 4, config = noBonus),
                ),
            )
            // Table de référence x1 (1/1, 1/2, 1/3, 2/3, 3/4) ; la table du jeu (x3) est celle des sections A à C.
            fun scaled(factor: Int) = BattleConfig(
                sagaValues = SagaValues(
                    atkByCost = listOf(0, 1, 1, 1, 2, 3).map { it * factor }, pvByCost = listOf(0, 1, 2, 3, 3, 4).map { it * factor },
                ),
            )
            section(
                "D. Sensibilité aux valeurs de saga (table x1, x2 et x4 ; la table du jeu est x3)",
                listOf(1, 2, 4).flatMap { f ->
                    listOf(
                        matchup("paire, table x$f", sagas = listOf(2), config = scaled(f)),
                        matchup("trio, table x$f", sagas = listOf(3), config = scaled(f)),
                    )
                },
            )
        }
        val out = File(BalancePool.reportsDir(), "cineclap-balance-synergy.md")
        out.writeText(report.toString())
        println("rapport écrit : $out")
    }
}
