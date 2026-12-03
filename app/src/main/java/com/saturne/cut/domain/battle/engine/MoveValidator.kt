package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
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
        val seated = IntArray(state.rooms.size) { state.rooms[it].seats(side).size }
        val films = IntArray(state.rooms.size) { r -> state.rooms[r].seats(side).count { it.card.def is FilmDef } }
        val played = IntArray(state.rooms.size)
        var spent = 0
        // Doublure : les sièges tels qu'ils seront au fil des poses, une carte pouvant en remplacer une autre
        val understudy = HashMap<Int, List<SeatedCard>>()
        for (i in placements.indices) {
            val p = placements[i]
            if (p.roomIndex !in seated.indices) return PlanError.InvalidRoom(p.roomIndex)
            for (j in 0 until i) if (placements[j].instanceId == p.instanceId) return PlanError.DuplicateCard(p.instanceId)
            val card = hand.firstOrNull { it.instanceId == p.instanceId } ?: return PlanError.CardNotInHand(p.instanceId)
            val effect = state.rooms[p.roomIndex].activeEffect
            spent += RoomRules.playCost(effect, card.def, state.turn, config)
            if (spent > energy) return PlanError.NotEnoughEnergy(spent, energy)
            if (isRoomLocked(state, side, p.roomIndex)) return PlanError.RoomLocked(p.roomIndex)
            if (RoomRules.forbids(effect, card.def, played[p.roomIndex], config)) return PlanError.CardNotAllowed(p.roomIndex)
            if (effect == RoomEffect.UNDERSTUDY) {
                val seats = understudy[p.roomIndex] ?: state.rooms[p.roomIndex].seats(side)
                val at = RoomRules.seatFor(effect, seats, card.def, p.replaces, config) ?: return PlanError.RoomFull(p.roomIndex)
                understudy[p.roomIndex] = RoomRules.seatAt(seats, at, SeatedCard(card, placedTurn = state.turn))
            } else {
                if (p.replaces != null) return PlanError.CardNotAllowed(p.roomIndex)
                if (!RoomRules.canSeat(effect, seated[p.roomIndex], films[p.roomIndex], card.def, config)) return PlanError.RoomFull(p.roomIndex)
            }
            seated[p.roomIndex]++
            played[p.roomIndex]++
            if (card.def is FilmDef) films[p.roomIndex]++
        }
        return null
    }
}
