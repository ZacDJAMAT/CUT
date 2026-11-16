package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationReport
import com.saturne.cut.domain.battle.sim.SimulationSpec
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Simulations d'équilibrage des decks réels, salles activées. Désactivé par défaut : CINECLAP_SIM_REAL=1
 * (CINECLAP_GAMES = graines par couple, 5 000 par défaut ; chaque graine est jouée deux fois, camps échangés).
 * Écrit app/build/reports/cineclap-decks-reels.md.
 */
class RealDecksSimulationTest {
    private val brokenThreshold = 0.60
    private fun pct(x: Double) = String.format(Locale.ROOT, "%.1f%%", x * 100)

    private fun run(a: NamedDeck, b: NamedDeck, greedyB: Boolean, games: Int): SimulationReport = BatchSimulator.run(
        SimulationSpec(games, 1_000L, a.cards, b.cards, GreedyAi(), if (greedyB) GreedyAi() else RandomAi, RealBattleConfig.WITH_ROOMS, mirror = true),
    )

    @Test fun simulateRealDecks() {
        assumeTrue("simulation désactivée (CINECLAP_SIM_REAL)", System.getenv("CINECLAP_SIM_REAL") == "1")
        val games = System.getenv("CINECLAP_GAMES")?.toInt() ?: 5_000
        val decks = RealDecks.all
        val gg = decks.map { a -> decks.map { b -> run(a, b, true, games) } }
        val gr = decks.map { a -> decks.map { b -> run(a, b, false, games) } }
        val out = StringBuilder()
        out.appendLine("# Decks réels : simulations d'équilibrage")
        out.appendLine()
        out.appendLine("Salles activées (IMAX, Art et Essai, Drive-in, Blindée, Casting Ouvert, Film Muet ; 3 distinctes tirées au hasard). " +
            "Formule : variante prudente. ${games * 2} parties par couple (${games} graines, camps échangés). Durée : 6 tours fixes.")
        out.appendLine()
        out.appendLine("Decks : " + decks.joinToString("; ") { "${it.name} (palier ${it.tier})" })
        fun matrix(title: String, m: List<List<SimulationReport>>) {
            out.appendLine("## $title")
            out.appendLine()
            out.appendLine("Taux de victoire du deck en ligne contre le deck en colonne (égalités à part).")
            out.appendLine()
            out.appendLine("| Ligne \\ colonne | " + decks.joinToString(" | ") { it.name } + " |")
            out.appendLine("|---|" + decks.joinToString("") { "---|" })
            decks.indices.forEach { i ->
                out.appendLine("| ${decks[i].name} | " + decks.indices.joinToString(" | ") { j ->
                    val r = m[i][j]
                    if (i == j) "${pct(r.winRate1)} (miroir ${pct(r.drawRate)} nuls)" else "${pct(r.winRate1)} (nuls ${pct(r.drawRate)})"
                } + " |")
            }
            out.appendLine()
        }
        matrix("Gloutonne contre gloutonne", gg)
        matrix("Gloutonne (ligne) contre aléatoire (colonne)", gr)
        out.appendLine("## Flops et égalités (gloutonne contre gloutonne, deck contre lui-même)")
        out.appendLine()
        out.appendLine("| Deck | Parties avec flop | Flop par carte posée (coûts 1 à 5) | Salles nulles | Égalités de partie |")
        out.appendLine("|---|---|---|---|---|")
        decks.indices.forEach { i ->
            val r = gg[i][i]
            val flops = (1..5).joinToString(" / ") { c -> if (r.placedByCost[c] > 0) pct(r.flopRateAtCost(c)) else "-" }
            out.appendLine("| ${decks[i].name} | ${pct(r.gamesWithFlop.toDouble() / r.games)} | $flops | ${pct(r.gameWithTiedRoomRate)} des parties | ${pct(r.drawRate)} |")
        }
        out.appendLine()
        out.appendLine("## Decks cassés (> ${(brokenThreshold * 100).toInt()} % contre un autre deck de même palier, gloutonne contre gloutonne)")
        out.appendLine()
        val broken = ArrayList<String>()
        decks.indices.forEach { i -> decks.indices.forEach { j ->
            if (i != j && decks[i].tier == decks[j].tier && gg[i][j].winRate1 > brokenThreshold) {
                broken += "${decks[i].name} bat ${decks[j].name} à ${pct(gg[i][j].winRate1)}"
            }
        } }
        out.appendLine(if (broken.isEmpty()) "Aucun." else broken.joinToString("\n") { "- $it" })
        out.appendLine()
        out.appendLine("## Autres écarts notables (decks de paliers différents, indicatif)")
        out.appendLine()
        decks.indices.forEach { i -> decks.indices.forEach { j ->
            if (i < j && decks[i].tier != decks[j].tier) {
                out.appendLine("- ${decks[i].name} (palier ${decks[i].tier}) contre ${decks[j].name} (palier ${decks[j].tier}) : ${pct(gg[i][j].winRate1)} / ${pct(gg[i][j].winRate2)}, nuls ${pct(gg[i][j].drawRate)}")
            }
        } }
        File(Suite.reportsDir(), "cineclap-decks-reels.md").writeText(out.toString())
        println(out)
    }
}
