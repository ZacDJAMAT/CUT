package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.model.PackStock

/**
 * Recharge des packs ordinaires : un pack toutes les [REFILL_INTERVAL_MS], au plus [MAX_STOCK] en réserve. Source unique
 * du rythme (le délai minimal entre deux ancres est repris dans `firestore.rules`).
 *
 * Le stock n'est pas stocké : il se déduit d'une seule date, l'ancre. Chaque intervalle écoulé depuis l'ancre vaut un
 * pack ; ouvrir un pack avance l'ancre d'un intervalle. Une ancre absente (joueur qui n'a jamais ouvert de pack ordinaire)
 * ou plus vieille que [FULL_WINDOW_MS] donne un stock plein : on ne cumule jamais au-delà du plafond.
 */
object PackRefill {
    const val MAX_STOCK = 5
    const val REFILL_INTERVAL_MS = 10 * 60 * 1000L

    /** Durée pour remplir un stock vide. */
    const val FULL_WINDOW_MS = MAX_STOCK * REFILL_INTERVAL_MS

    /**
     * Stock à [nowMs]. Une ancre dans le futur (horloge reculée) donne 0 pack et un prochain pack dans un intervalle au
     * plus : le joueur n'attend jamais plus qu'un intervalle à cause de l'horloge, et le stock n'est jamais négatif.
     */
    fun stockAt(anchorMs: Long?, nowMs: Long): PackStock.Limited {
        val start = effectiveAnchor(anchorMs, nowMs)
        val available = ((nowMs - start) / REFILL_INTERVAL_MS).toInt()
        val full = available >= MAX_STOCK
        val nextPackAtMs = if (full) null else start + (available + 1) * REFILL_INTERVAL_MS
        return PackStock.Limited(available, nextPackAtMs)
    }

    /**
     * Nouvelle ancre après l'ouverture de [count] packs à [nowMs] : l'ancre avance d'autant d'intervalles. Null si le stock
     * n'en couvre pas autant (ouverture refusée, rien n'est retiré).
     */
    fun afterOpening(anchorMs: Long?, nowMs: Long, count: Int = 1): Long? {
        require(count > 0) { "Au moins un pack à ouvrir : $count" }
        val start = effectiveAnchor(anchorMs, nowMs)
        return if ((nowMs - start) / REFILL_INTERVAL_MS >= count) start + count * REFILL_INTERVAL_MS else null
    }

    /** Ancre ramenée entre `now - FULL_WINDOW_MS` (stock plein) et `now` (stock vide). */
    private fun effectiveAnchor(anchorMs: Long?, nowMs: Long): Long {
        val oldest = nowMs - FULL_WINDOW_MS
        return maxOf(minOf(anchorMs ?: oldest, nowMs), oldest)
    }
}
