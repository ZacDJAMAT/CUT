package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.RoomCaptured
import com.saturne.cut.domain.battle.model.RoomCaptures
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side

/**
 * Capture des salles et victoire. CineClap/02-regles/regles-combat.md section 7.
 * Victoire à la majorité de salles (1 salle contre 0 suffit), confirmée par l'utilisateur le 2026-11-17 (section 7).
 */
object CaptureResolver {
    fun capture(state: BattleState, config: BattleConfig, sink: EventSink = NoOpSink): RoomCaptures {
        val n = RoomRules.maxSeats(config)
        val atk = IntArray(n)
        val pv = IntArray(n)
        val dir = IntArray(n)
        val camps = Side.entries.associateWith { CampContext.of(state, it) }
        val byRoom = ArrayList<Side?>(state.rooms.size)
        var totalA = 0
        var totalB = 0
        for (room in state.rooms) {
            var pvA = 0; var pvB = 0; var bonusA = 0; var bonusB = 0; var atkA = 0; var atkB = 0
            for (side in Side.entries) {
                val seats = room.seats(side)
                AuraCalculator.compute(
                    seats, room.activeEffect, state.turn, config, atk, pv, dir, room.seats(side.opponent), room.index, camps.getValue(side),
                )
                var total = 0
                var bonus = 0
                var attack = 0
                for (i in seats.indices) {
                    // L'ATK compte même flop pour « Flop culte » ; les autres flops valent 0
                    attack += atk[i]
                    if (seats[i].flopped || pv[i] == 0) continue
                    val effective = (pv[i] - seats[i].damage).coerceAtLeast(0)
                    total += effective
                    bonus += minOf(dir[i], effective)
                }
                if (side == Side.A) { pvA = total; bonusA = bonus; atkA = attack } else { pvB = total; bonusB = bonus; atkB = attack }
            }
            // Box-office : l'ATK départage la salle ; le total des PV de la partie reste celui des PV
            val byAtk = room.activeEffect == RoomEffect.BOX_OFFICE
            val scoreA = if (byAtk) atkA else pvA
            val scoreB = if (byAtk) atkB else pvB
            val winner = when {
                scoreA > scoreB -> Side.A
                scoreB > scoreA -> Side.B
                else -> null
            }
            byRoom += winner
            totalA += pvA
            totalB += pvB
            sink.emitLazy { RoomCaptured(room.index, winner, pvA, pvB, bonusA, bonusB, byAtk, atkA, atkB) }
        }
        return RoomCaptures(byRoom, totalA, totalB)
    }

    /** Plus de salles gagne ; à égalité, plus grand total de PV ; sinon égalité. */
    fun outcome(captures: RoomCaptures): GameOutcome {
        val a = captures.count(Side.A)
        val b = captures.count(Side.B)
        val winner = when {
            a > b -> Side.A
            b > a -> Side.B
            captures.totalPvA > captures.totalPvB -> Side.A
            captures.totalPvB > captures.totalPvA -> Side.B
            else -> null
        }
        return if (winner == null) GameOutcome.Draw(captures) else GameOutcome.Win(winner, captures)
    }
}
