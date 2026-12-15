package com.saturne.cut.tools.ai

import kotlin.math.pow

/** Résultat agrégé de [games] parties de [first] contre [second] : [score] du premier (victoire 1, égalité 0,5). */
data class Matchup(val first: Int, val second: Int, val score: Double, val games: Int)

/** Notes Elo ajustées sur un tournoi : maximum de vraisemblance logistique, par montée de gradient. */
object EloFit {
    /** Notes de [count] joueurs, la note du joueur 0 valant [anchor]. */
    fun fit(count: Int, results: List<Matchup>, anchor: Double = 1000.0): DoubleArray {
        val r = DoubleArray(count)
        repeat(ITERATIONS) {
            val grad = DoubleArray(count)
            val weight = DoubleArray(count)
            for (m in results) {
                val p = 1 / (1 + 10.0.pow(-(r[m.first] - r[m.second]) / 400))
                val g = m.games * (m.score - p)
                grad[m.first] += g; grad[m.second] -= g
                weight[m.first] += m.games; weight[m.second] += m.games
            }
            for (i in 0 until count) if (weight[i] > 0) r[i] += STEP * grad[i] / weight[i]
            val shift = r[0]
            for (i in 0 until count) r[i] -= shift
        }
        return DoubleArray(count) { r[it] + anchor }
    }

    private const val ITERATIONS = 20_000
    private const val STEP = 150.0
}
