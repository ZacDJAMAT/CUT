package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.model.DamageDealt
import org.junit.Assert.*
import org.junit.Test

/** CineClap/02-regles/regles-combat.md section 6 : le combat. */
class CombatResolverTest {
    private val big = film("BIG", atk = 0, pv = 90)

    @Test
    fun surplusIsLost() {
        val sink = ListSink()
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 10, 50))), b = listOf(seat(12, film("X", 0, 3))))))
        val r = Kit.resolve(s, sink = sink)
        val target = r.rooms[0].seatsB[0]
        assertEquals(3, target.damage)
        assertTrue(target.flopped)
        val d = sink.events.filterIsInstance<DamageDealt>().single()
        assertEquals(3, d.amount)
        assertEquals(7, d.lost)
    }

    @Test
    fun damageIsPersistent_e3_15pv_minus6_minus6_leaves3() {
        val e3 = film("E3", 6, 15, 3)
        var s = Kit.state(3, listOf(room(0, a = listOf(seat(0, film("K", 6, 90))), b = listOf(seat(12, e3)))))
        s = Kit.advance(s)
        s = Kit.resolve(s)
        val e = s.rooms[0].seatsB[0]
        assertEquals(12, e.damage)
        assertFalse(e.flopped)
        assertEquals(3, e3.pv - e.damage)
    }

    @Test
    fun combatIsSimultaneous_c1VsC1_flopTogether() {
        val c1 = film("C1", 3, 2)
        val s = Kit.state(3, listOf(room(0, a = listOf(seat(0, c1)), b = listOf(seat(12, c1)))))
        val r = Kit.resolve(s)
        assertTrue(r.rooms[0].seatsA[0].flopped)
        assertTrue(r.rooms[0].seatsB[0].flopped)
    }

    @Test
    fun personsAreNotTargetedAndDoNotAttack() {
        val s = Kit.state(3, listOf(room(0,
            a = listOf(seat(0, film("K", 4, 50))),
            b = listOf(seat(12, Kit.actor("P", 0)), seat(13, film("X", 0, 20))),
        )))
        val r = Kit.resolve(s)
        assertEquals(0, r.rooms[0].seatsB[0].damage)
        assertEquals(4, r.rooms[0].seatsB[1].damage)
        // Aucun film vivant côté A ne subit rien : les personnes n'ont pas d'ATK.
        assertEquals(0, r.rooms[0].seatsA[0].damage)
    }

    @Test
    fun remainderGoesInSeatOrder_skippingFlops() {
        val s = Kit.state(3, listOf(room(0,
            a = listOf(seat(0, film("K", 5, 50))),
            b = listOf(
                seat(12, big, damage = 90, flopped = true),
                seat(13, big), seat(14, big),
            ),
        )))
        val r = Kit.resolve(s)
        assertEquals(90, r.rooms[0].seatsB[0].damage)
        assertEquals(3, r.rooms[0].seatsB[1].damage)
        assertEquals(2, r.rooms[0].seatsB[2].damage)
    }

    @Test
    fun noLivingTarget_damageIsLost() {
        val sink = ListSink()
        val s = Kit.state(3, listOf(room(0,
            a = listOf(seat(0, film("K", 9, 50))),
            b = listOf(seat(12, Kit.director("P", 3))),
        )))
        val r = Kit.resolve(s, sink = sink)
        assertEquals(0, r.rooms[0].seatsB[0].damage)
        assertTrue(sink.events.filterIsInstance<DamageDealt>().isEmpty())
    }
}
