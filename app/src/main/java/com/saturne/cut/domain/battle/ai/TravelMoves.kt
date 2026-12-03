package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan

/**
 * Cinéma Ambulant, règle minimale de l'IA : un film ne part que s'il fait passer en tête une salle qu'elle ne tient pas,
 * sans lui faire perdre la salle qu'il quitte. Estimation sur les PV restants imprimés ; ne regarde que le plateau.
 */
object TravelMoves {
    fun addTo(plan: TurnPlan, state: BattleState, side: Side, config: BattleConfig): TurnPlan {
        fun pv(seats: List<SeatedCard>) = seats.sumOf { s -> if (s.flopped) 0 else (((s.card.def as? FilmDef)?.pv ?: 0) - s.damage).coerceAtLeast(0) }
        val mine = IntArray(state.rooms.size) { pv(state.rooms[it].seats(side)) }
        val theirs = IntArray(state.rooms.size) { pv(state.rooms[it].seats(side.opponent)) }
        var result = plan
        for ((from, room) in state.rooms.withIndex()) {
            for (seat in room.seats(side)) {
                if (!MoveValidator.canLeave(state, side, from, seat, config)) continue
                val value = pv(listOf(seat))
                if (value == 0 || (mine[from] > theirs[from] && mine[from] - value <= theirs[from])) continue
                for (to in state.rooms.indices) {
                    if (to == from || mine[to] > theirs[to] || mine[to] + value <= theirs[to]) continue
                    val candidate = result.copy(moves = result.moves + MoveCard(seat.card.instanceId, to))
                    if (MoveValidator.validate(state, side, candidate, config) != null) continue
                    result = candidate
                    mine[from] -= value
                    mine[to] += value
                    break
                }
            }
        }
        return result
    }
}
