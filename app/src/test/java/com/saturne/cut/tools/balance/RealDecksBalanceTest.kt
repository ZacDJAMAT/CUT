package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationSpec
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Garde-fou : les 5 decks d'équilibrage (`RealDecks.all`) restent du même niveau (CineClap/03-stats/calcul-stats.md,
 * « Objectifs mesurables »). IA tactique des deux côtés, salles neutres puis salles à effet, graines distinctes de celles
 * de `DeckSearchTest`. Bandes larges (bruit : environ 1 point sur une moyenne) : si ce test casse après un changement de
 * formule ou de salle, relancer `RealDecksMatrixTest` et `DeckSearchTest` plutôt qu'élargir les bandes.
 */
class RealDecksBalanceTest {
    private val ai = SmartAi()

    private fun winRates(decks: List<NamedDeck>, config: BattleConfig): Array<DoubleArray> {
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        try {
            val jobs = ArrayList<Triple<Int, Int, Future<Double>>>()
            for (i in decks.indices) for (j in i + 1 until decks.size) {
                jobs += Triple(i, j, pool.submit<Double> {
                    BatchSimulator.run(SimulationSpec(SEEDS, 555_000L, decks[i].cards, decks[j].cards, ai, ai, config, mirror = true)).winRate1
                })
            }
            val rates = Array(decks.size) { DoubleArray(decks.size) { Double.NaN } }
            for ((i, j, f) in jobs) { rates[i][j] = f.get(); rates[j][i] = 1 - rates[i][j] }
            return rates
        } finally {
            pool.shutdown()
        }
    }

    @Test fun noDeckIsFarFromFiftyPercentAgainstTheOthers() {
        val decks = RealDecks.all
        for ((label, config) in listOf("salles neutres" to BattleConfig(), "salles à effet" to RealBattleConfig.WITH_ROOMS)) {
            val rates = winRates(decks, config)
            for (i in decks.indices) {
                val others = decks.indices.filter { it != i }
                val avg = others.map { rates[i][it] }.average()
                assertTrue("${decks[i].name} ($label) : moyenne ${"%.1f".format(avg * 100)} %", avg in AVG_BAND)
                for (j in others) assertTrue("${decks[i].name} contre ${decks[j].name} ($label) : ${"%.1f".format(rates[i][j] * 100)} %", rates[i][j] in PAIR_BAND)
            }
        }
    }

    private companion object {
        const val SEEDS = 400
        val AVG_BAND = 0.38..0.62
        val PAIR_BAND = 0.25..0.75
    }
}
