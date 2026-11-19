package com.saturne.cut.domain.battle.stats

import kotlin.math.roundToInt

/** Forme d'un film selon sa part d'ATK (section 3). */
enum class StatShape { TANK, BALANCED, GLASS_CANNON }

/** ATK et PV d'un film ou d'une série. */
data class FilmStats(val atk: Int, val pv: Int)

/**
 * Formule de stats, fonctions pures. CineClap/03-stats/calcul-stats.md sections 1, 3 et 5.
 * Tous les réglages viennent de [FormulaConfig].
 */
object CardStatsFormula {
    private const val SHAPE_TANK_BELOW = 0.4
    private const val SHAPE_GLASS_ABOVE = 0.6
    private const val DEFAULT_SHARE = 0.5

    /** Coût (1 à 5) d'après le rang de notoriété (0 à 100). */
    fun costOf(notoriety: Double, c: FormulaConfig = FormulaConfig()): Int {
        for (cost in 1..c.maxCost) if (notoriety < c.bandBounds[cost] || cost == c.maxCost) return cost
        return c.maxCost
    }

    /** Position (0 à 1) de la carte dans sa bande de coût. */
    fun positionInBand(notoriety: Double, cost: Int, c: FormulaConfig = FormulaConfig()): Double {
        val lo = c.bandBounds[cost - 1]
        val hi = c.bandBounds[cost]
        return ((notoriety - lo) / (hi - lo)).coerceIn(0.0, 1.0)
    }

    private fun variationFactor(u: Double, c: FormulaConfig) = (1 - c.variation) + 2 * c.variation * u

    /** Valeur totale (ATK et PV confondus) d'un film de coût [cost] à la position [u] de sa bande. */
    fun value(cost: Int, u: Double, c: FormulaConfig = FormulaConfig()): Double =
        c.statScale * cost * c.costValueScale[cost] * variationFactor(u, c)

    /** ATK et PV d'un film pour une part d'ATK [share]. */
    fun filmStats(cost: Int, u: Double, share: Double, c: FormulaConfig = FormulaConfig()): FilmStats {
        val v = value(cost, u, c)
        val atk = (share * v / (c.efficiency * c.combatsByCost[cost])).roundToInt().coerceAtLeast(0)
        val pv = ((1 - share) * v).roundToInt().coerceAtLeast(1)
        return FilmStats(atk, pv)
    }

    private fun personBonus(table: List<Int>, cost: Int, u: Double, extra: Double, c: FormulaConfig): Int {
        val factor = (1 - c.personVariation) + 2 * c.personVariation * u
        return (table[cost] * (c.statScale / 10.0) * extra * factor).roundToInt().coerceAtLeast(1)
    }

    /** Bonus d'ATK d'un acteur. */
    fun actorBonus(cost: Int, u: Double, c: FormulaConfig = FormulaConfig()): Int =
        personBonus(c.actorBonusByCost, cost, u, c.actorMultiplier, c)

    /** Bonus de PV d'un réalisateur. */
    fun directorBonus(cost: Int, u: Double, c: FormulaConfig = FormulaConfig()): Int =
        personBonus(c.directorBonusByCost, cost, u, c.directorMultiplier, c)

    /** Part d'ATK (0,2 à 0,8) : populaire mais mal noté tend vers l'ATK, discret mais bien noté vers les PV. */
    fun shareOf(popPercentile: Double, qualPercentile: Double, c: FormulaConfig = FormulaConfig()): Double =
        (DEFAULT_SHARE + c.shareSlope * (popPercentile - qualPercentile)).coerceIn(c.shareMin, c.shareMax)

    fun shapeOf(share: Double): StatShape = when {
        share < SHAPE_TANK_BELOW -> StatShape.TANK
        share > SHAPE_GLASS_ABOVE -> StatShape.GLASS_CANNON
        else -> StatShape.BALANCED
    }

    /** Note moyenne bayésienne : tire les films peu votés vers la moyenne globale. */
    fun bayesQuality(voteAverage: Double, voteCount: Double, c: FormulaConfig = FormulaConfig()): Double =
        voteCount / (voteCount + c.bayesWeight) * voteAverage + c.bayesWeight / (voteCount + c.bayesWeight) * c.bayesMean

    /**
     * Rang (0 à 1) de [x] parmi [values] sans en faire partie : part des valeurs plus petites, ex aequo pour moitié.
     * Sert à classer une mythique parmi les cartes non mythiques de son coût d'équivalent. Rang médian si [values] est vide.
     */
    fun percentileAmong(values: DoubleArray, x: Double): Double {
        if (values.isEmpty()) return DEFAULT_SHARE
        var below = 0.0
        for (v in values) if (v < x) below += 1.0 else if (v == x) below += 0.5
        return below / values.size
    }

    /** Percentiles (0 à 1) des valeurs ; les ex aequo prennent le rang moyen. */
    fun percentiles(values: DoubleArray): DoubleArray {
        val n = values.size
        if (n == 1) return doubleArrayOf(0.5)
        val order = values.indices.sortedBy { values[it] }
        val out = DoubleArray(n)
        var i = 0
        while (i < n) {
            var j = i
            while (j + 1 < n && values[order[j + 1]] == values[order[i]]) j++
            val avg = (i + j) / 2.0 / (n - 1)
            for (t in i..j) out[order[t]] = avg
            i = j + 1
        }
        return out
    }
}
