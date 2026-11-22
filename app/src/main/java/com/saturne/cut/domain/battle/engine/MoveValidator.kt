package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan

/** Légalité d'un plan. CineClap/02-regles/regles-combat.md section 4 (énergie, sièges, pose à l'aveugle) et Porte fermée. */
object MoveValidator {
    /**
     * Porte fermée : personne ne peut plus poser en [roomIndex] (ni l'adversaire, ni le camp de la Psychose) tant qu'une
     * Psychose vivante, posée un tour précédent, s'y trouve. [side] est gardé pour les appelants, le verrou vaut pour les deux camps.
     */
    @Suppress("UNUSED_PARAMETER")
    fun isRoomLocked(state: BattleState, side: Side, roomIndex: Int): Boolean {
        val room = state.rooms.getOrNull(roomIndex) ?: return false
        return Side.entries.any { camp -> room.seats(camp).any { AuraCalculator.isActive(it, MythicAbility.PORTE_FERMEE) && it.placedTurn < state.turn } }
    }

    /** Renvoie la première erreur du plan, ou null s'il est légal. Les poses sont évaluées dans l'ordre. */
    fun validate(state: BattleState, side: Side, plan: TurnPlan, config: BattleConfig): PlanError? {
        val hand = state.player(side).hand
        val energy = state.player(side).energy
        val placements = plan.placements
        val seatsUsed = IntArray(state.rooms.size) { state.rooms[it].seats(side).size }
        var spent = 0
        for (i in placements.indices) {
            val p = placements[i]
            if (p.roomIndex !in seatsUsed.indices) return PlanError.InvalidRoom(p.roomIndex)
            for (j in 0 until i) if (placements[j].instanceId == p.instanceId) return PlanError.DuplicateCard(p.instanceId)
            val card = hand.firstOrNull { it.instanceId == p.instanceId } ?: return PlanError.CardNotInHand(p.instanceId)
            spent += card.def.cost
            if (spent > energy) return PlanError.NotEnoughEnergy(spent, energy)
            if (isRoomLocked(state, side, p.roomIndex)) return PlanError.RoomLocked(p.roomIndex)
            if (seatsUsed[p.roomIndex] >= config.seatsPerSide) return PlanError.RoomFull(p.roomIndex)
            seatsUsed[p.roomIndex]++
        }
        return null
    }
}
