package com.saturne.cut.domain.battle.stats

/** Ligne de l'export de la base. [mediaType] : 0 film, 1 série, 2 personne. */
data class CardSourceRow(
    val dbId: Int,
    val mediaType: Int,
    val rarityId: Int,
    val notoriety: Double,
    val voteAverage: Double,
    val voteCount: Double,
) {
    val isPerson: Boolean get() = mediaType == MEDIA_PERSON

    /** Mythique : coût de son équivalent non mythique + [FormulaConfig.mythicCostBonus], stats de cet équivalent. */
    val isMythic: Boolean get() = rarityId == MYTHIC_RARITY_ID

    companion object {
        const val MEDIA_PERSON = 2
        const val MYTHIC_RARITY_ID = 5
    }
}

/**
 * Stats calculées d'une ligne. Pour un film, les bonus valent 0 ; pour une personne, ATK et PV valent 0.
 * [cost] est le coût en énergie (celui de l'équivalent + 1 pour une mythique) ; [position] est la position dans la bande
 * du coût d'équivalent.
 */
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
 * (note bayésienne) parmi les films du même coût. CineClap/03-stats/calcul-stats.md sections 3 et 6.
 * Les mythiques ne comptent pas dans les rangs (les stats des autres cartes ne dépendent pas d'elles) : chacune est
 * classée parmi les films non mythiques de son coût d'équivalent, puis reçoit leurs stats.
 */
object CardStatsPool {
    fun compute(rows: List<CardSourceRow>, c: FormulaConfig = FormulaConfig()): Map<Int, ComputedStats> {
        // Coût d'équivalent (sans le surcoût des mythiques) : il fixe la bande, la valeur et le rang.
        val equivalentCosts = IntArray(rows.size) { CardStatsFormula.costOf(rows[it].notoriety, c) }
        val shares = DoubleArray(rows.size) { 0.5 }
        for (cost in 1..c.maxCost) {
            val idx = rows.indices.filter { !rows[it].isPerson && !rows[it].isMythic && equivalentCosts[it] == cost }
            val pop = DoubleArray(idx.size) { rows[idx[it]].voteCount }
            val qual = DoubleArray(idx.size) { CardStatsFormula.bayesQuality(rows[idx[it]].voteAverage, rows[idx[it]].voteCount, c) }
            if (idx.isNotEmpty()) {
                val pops = CardStatsFormula.percentiles(pop)
                val quals = CardStatsFormula.percentiles(qual)
                idx.forEachIndexed { k, i -> shares[i] = CardStatsFormula.shareOf(pops[k], quals[k], c) }
            }
            for (i in rows.indices) {
                val r = rows[i]
                if (!r.isMythic || r.isPerson || equivalentCosts[i] != cost) continue
                shares[i] = CardStatsFormula.shareOf(
                    CardStatsFormula.percentileAmong(pop, r.voteCount),
                    CardStatsFormula.percentileAmong(qual, CardStatsFormula.bayesQuality(r.voteAverage, r.voteCount, c)),
                    c,
                )
            }
        }
        val out = HashMap<Int, ComputedStats>(rows.size * 2)
        rows.forEachIndexed { i, r ->
            val statCost = equivalentCosts[i]
            val cost = if (r.isMythic) statCost + c.mythicCostBonus else statCost
            val u = CardStatsFormula.positionInBand(r.notoriety, statCost, c)
            val fixed = if (r.isMythic) c.mythicOverrides[r.dbId] else null
            out[r.dbId] = if (fixed != null) {
                ComputedStats(fixed.cost, u, shares[i], fixed.atk, fixed.pv, 0, 0)
            } else if (r.isPerson) {
                ComputedStats(cost, u, 0.5, 0, 0, CardStatsFormula.actorBonus(statCost, u, c), CardStatsFormula.directorBonus(statCost, u, c))
            } else {
                val s = CardStatsFormula.filmStats(statCost, u, shares[i], c)
                ComputedStats(cost, u, shares[i], s.atk, s.pv, 0, 0)
            }
        }
        return out
    }
}
