package com.saturne.cut.domain.battle.engine

/** Répartition entière de l'ATK. CineClap/02-regles/regles-combat.md section 6. */
object DamageDistributor {
    /**
     * Remplit `out[0 until targetCount]` : division entière, reste distribué un par un dans l'ordre des sièges.
     * Renvoie la part perdue (tout l'ATK s'il n'y a aucune cible, sinon 0). Sans allocation.
     */
    fun distribute(totalAtk: Int, targetCount: Int, out: IntArray): Int {
        if (targetCount <= 0) return totalAtk
        val base = totalAtk / targetCount
        val remainder = totalAtk % targetCount
        for (i in 0 until targetCount) out[i] = base + if (i < remainder) 1 else 0
        return 0
    }
}
