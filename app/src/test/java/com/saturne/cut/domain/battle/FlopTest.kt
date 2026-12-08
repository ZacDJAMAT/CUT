package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.CaptureResolver
import com.saturne.cut.domain.battle.engine.PlanError
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/regles-combat.md sections 4 (sièges) et 6 (flop). */
class FlopTest {
    private val cheap = film("F", 0, 5)

    @Test
    fun flopKeepsItsSeat_fifthFilmRefused() {
        val seatsB = listOf(
            seat(12, cheap, damage = 5, flopped = true), seat(13, cheap), seat(14, cheap), seat(15, cheap),
        )
        val newcomer = Kit.card(16, cheap)
        val s = Kit.state(3, listOf(room(0, b = seatsB)), handB = listOf(newcomer))
        val r = BattleEngine.resolveTurn(s, TurnPlan.EMPTY, Kit.plan(16 to 0), Kit.config)
        assertEquals(TurnResolution.Rejected(Side.B, PlanError.RoomFull(0)), r)
    }

    @Test
    fun flopIsDefinitive_laterDirectorDoesNotRevive_andCapturesZero() {
        val e1 = film("E1", 2, 5)
        val r3 = Kit.director("R3", 4, 3)
        var s = Kit.state(
            3,
            listOf(room(0, a = listOf(seat(0, film("K", 5, 90))), b = listOf(seat(12, e1)))),
            handB = listOf(Kit.card(13, r3)),
        )
        s = Kit.advance(s)
        assertTrue(s.rooms[0].seatsB[0].flopped)
        s = Kit.resolve(s.copy(playerB = s.playerB.copy(hand = listOf(Kit.card(13, r3)))), planB = Kit.plan(13 to 0))
        val e = s.rooms[0].seatsB[0]
        assertTrue("le flop est définitif", e.flopped)
        assertEquals(0, CaptureResolver.capture(s, Kit.config).totalPvB)
    }
}
