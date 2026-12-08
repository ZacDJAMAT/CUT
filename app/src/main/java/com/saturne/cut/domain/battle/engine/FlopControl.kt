package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side

/** Contrôle des flops. Un flop est définitif et la carte garde son siège (regles-combat.md sections 4 et 6). */
internal object FlopControl {
    /** Marque flop tout film vivant dont les dégâts atteignent ses PV effectifs [pv]. Renvoie la même liste si rien ne change. */
    fun apply(roomIndex: Int, side: Side, seats: List<SeatedCard>, pv: IntArray, sink: EventSink): List<SeatedCard> {
        var result: MutableList<SeatedCard>? = null
        for (i in seats.indices) {
            val s = seats[i]
            if (s.flopped || s.card.def !is FilmDef || s.damage < pv[i]) continue
            if (result == null) result = seats.toMutableList()
            result[i] = s.copy(flopped = true)
            sink.emitLazy { CardFlopped(side, s.card.instanceId, roomIndex) }
        }
        return result ?: seats
    }
}
