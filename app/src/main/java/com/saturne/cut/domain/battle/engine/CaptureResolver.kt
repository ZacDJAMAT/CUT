package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*

/**
 * Capture des salles et victoire. CineClap/02-regles/regles-combat.md section 7.
 * Victoire à la majorité de salles (1 salle contre 0 suffit), confirmée par l'utilisateur le 2026-11-17 (section 7).
 */
object CaptureResolver {
    fun capture(state: BattleState, config: BattleConfig, sink: EventSink = NoOpSink): RoomCaptures {
        val n = config.seatsPerSide
        val atk = IntArray(n)
        val pv = IntArray(n)
        val dir = IntArray(n)
        val camps = Side.entries.associateWith { CampContext.of(state, it) }
        val byRoom = ArrayList<Side?>(state.rooms.size)
        var totalA = 0
        var totalB = 0
        for (room in state.rooms) {
            var pvA = 0; var pvB = 0; var bonusA = 0; var bonusB = 0
            for (side in Side.entries) {
                val seats = room.seats(side)
                AuraCalculator.compute(
                    seats, room.activeEffect, state.turn, config, atk, pv, dir, room.seats(side.opponent), room.index, camps.getValue(side),
                )
                var total = 0
                var bonus = 0
                for (i in seats.indices) {
                    if (seats[i].flopped || pv[i] == 0) continue
                    val effective = (pv[i] - seats[i].damage).coerceAtLeast(0)
                    total += effective
                    bonus += minOf(dir[i], effective)
                }
                if (side == Side.A) { pvA = total; bonusA = bonus } else { pvB = total; bonusB = bonus }
            }
            val winner = when {
                pvA > pvB -> Side.A
                pvB > pvA -> Side.B
                else -> null
            }
            byRoom += winner
            totalA += pvA
            totalB += pvB
            sink.emitLazy { RoomCaptured(room.index, winner, pvA, pvB, bonusA, bonusB) }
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
