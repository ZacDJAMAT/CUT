package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.CaptureResolver
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.RoomCaptures
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/regles-combat.md section 7 (+ décision de victoire à la majorité de salles). */
class CaptureVictoryTest {
    private fun pvFilm(id: Int, pv: Int) = seat(id, film("F$id", 0, pv))
    private fun r(i: Int, a: Int, b: Int) = room(i, a = listOf(pvFilm(i, a)), b = listOf(pvFilm(12 + i, b)))

    private fun captures(vararg ab: Pair<Int, Int>): RoomCaptures {
        val rooms = ab.mapIndexed { i, p -> r(i, p.first, p.second) }
        return CaptureResolver.capture(Kit.state(6, rooms), Kit.config)
    }

    @Test fun twentyVsNineteen_goesToA() {
        assertEquals(Side.A, captures(20 to 19, 0 to 0, 0 to 0).byRoom[0])
    }

    @Test fun equalPv_nobodyCaptures() {
        assertNull(captures(15 to 15, 0 to 0, 0 to 0).byRoom[0])
    }

    @Test fun flopsCountZero() {
        val flop = seat(0, film("F", 0, 30), damage = 30, flopped = true)
        val s = Kit.state(6, listOf(room(0, a = listOf(flop), b = listOf(pvFilm(12, 1)))))
        val c = CaptureResolver.capture(s, Kit.config)
        assertEquals(Side.B, c.byRoom[0])
        assertEquals(0, c.totalPvA)
    }

    @Test fun twoRooms_wins() {
        val c = captures(10 to 5, 10 to 5, 1 to 9)
        assertEquals(GameOutcome.Win(Side.A, c), CaptureResolver.outcome(c))
    }

    @Test fun oneRoomVsZero_winsByMajority() {
        val c = captures(10 to 5, 7 to 7, 3 to 3)
        assertEquals(Side.A, (CaptureResolver.outcome(c) as GameOutcome.Win).winner)
    }

    @Test fun oneOneAndATie_tiebreakOnTotalPv() {
        val c = captures(30 to 10, 10 to 11, 5 to 5)
        assertEquals(Side.A, (CaptureResolver.outcome(c) as GameOutcome.Win).winner)
    }

    @Test fun oneOneAndATie_equalTotals_isDraw() {
        val c = captures(20 to 10, 10 to 20, 5 to 5)
        assertTrue(CaptureResolver.outcome(c) is GameOutcome.Draw)
    }

    @Test fun allTied_isDraw() {
        assertTrue(CaptureResolver.outcome(captures(5 to 5, 5 to 5, 5 to 5)) is GameOutcome.Draw)
    }

    @Test fun lastTurnEndsGame_withOutcome() {
        val s = Kit.state(6, listOf(r(0, 10, 5), r(1, 10, 5), r(2, 1, 9)))
        val end = Kit.resolve(s)
        assertEquals(TurnPhase.FINISHED, end.phase)
        assertEquals(Side.A, (end.outcome as GameOutcome.Win).winner)
    }
}
