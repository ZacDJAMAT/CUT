package com.saturne.cut.domain.battle.stats

/** Ligne de l'export de la base (mythiques exclus). [mediaType] : 0 film, 1 série, 2 personne. */
data class CardSourceRow(
    val dbId: Int,
    val mediaType: Int,
    val rarityId: Int,
    val notoriety: Double,
    val voteAverage: Double,
    val voteCount: Double,
) {
    val isPerson: Boolean get() = mediaType == MEDIA_PERSON

    companion object {
        const val MEDIA_PERSON = 2
    }
}

/** Stats calculées d'une ligne. Pour un film, les bonus valent 0 ; pour une personne, ATK et PV valent 0. */
data class ComputedStats(
    val cost: Int,
    val position: Double,
    val share: Double,
    val atk: Int,
    val pv: Int,
    val actorBonus: Int,
    val directorBonus: Int,
)

/**
 * Calcule les stats de toute la base : la part d'ATK d'un film dépend de son rang de popularité (votes) et de qualité
 * (note bayésienne) parmi les films du même coût. CineClap/03-stats/calcul-stats.md section 3.
 */
object CardStatsPool {
    fun compute(rows: List<CardSourceRow>, c: FormulaConfig = FormulaConfig()): Map<Int, ComputedStats> {
        val costs = IntArray(rows.size) { CardStatsFormula.costOf(rows[it].notoriety, c) }
        val shares = DoubleArray(rows.size) { 0.5 }
        for (cost in 1..c.maxCost) {
            val idx = rows.indices.filter { !rows[it].isPerson && costs[it] == cost }
            if (idx.isEmpty()) continue
            val pops = CardStatsFormula.percentiles(DoubleArray(idx.size) { rows[idx[it]].voteCount })
            val quals = CardStatsFormula.percentiles(
                DoubleArray(idx.size) { CardStatsFormula.bayesQuality(rows[idx[it]].voteAverage, rows[idx[it]].voteCount, c) },
            )
            idx.forEachIndexed { k, i -> shares[i] = CardStatsFormula.shareOf(pops[k], quals[k], c) }
        }
        val out = HashMap<Int, ComputedStats>(rows.size * 2)
        rows.forEachIndexed { i, r ->
            val cost = costs[i]
            val u = CardStatsFormula.positionInBand(r.notoriety, cost, c)
            out[r.dbId] = if (r.isPerson) {
                ComputedStats(cost, u, 0.5, 0, 0, CardStatsFormula.actorBonus(cost, u, c), CardStatsFormula.directorBonus(cost, u, c))
            } else {
                val s = CardStatsFormula.filmStats(cost, u, shares[i], c)
                ComputedStats(cost, u, shares[i], s.atk, s.pv, 0, 0)
            }
        }
        return out
    }
}
