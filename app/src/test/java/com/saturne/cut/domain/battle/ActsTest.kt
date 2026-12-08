package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.CombatSkipReason
import com.saturne.cut.domain.battle.model.CombatSkipped
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/regles-combat.md section 4 : les actes. */
class ActsTest {
    @Test
    fun noDamageTurns1And2_combatFrom3To6() {
        val sink = ListSink()
        var s = Kit.state(1, listOf(room(0, a = listOf(seat(0, film("K", 5, 90))), b = listOf(seat(12, film("X", 5, 90))))))
        val damageAfterTurn = IntArray(7)
        for (turn in 1..6) {
            s = Kit.resolve(s, sink = sink)
            damageAfterTurn[turn] = s.rooms[0].seatsB[0].damage
            if (turn < 6) s = com.saturne.cut.domain.battle.engine.BattleEngine.beginTurn(s, Kit.config, sink)
        }
        assertEquals(0, damageAfterTurn[1]); assertEquals(0, damageAfterTurn[2])
        assertEquals(5, damageAfterTurn[3]); assertEquals(10, damageAfterTurn[4])
        assertEquals(15, damageAfterTurn[5]); assertEquals(20, damageAfterTurn[6])
        val skipped = sink.events.filterIsInstance<CombatSkipped>().filter { it.reason == CombatSkipReason.ACT_ONE }
        assertTrue(skipped.isNotEmpty())
    }
}
