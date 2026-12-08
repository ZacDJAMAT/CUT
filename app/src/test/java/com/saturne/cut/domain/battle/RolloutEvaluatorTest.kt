package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.director
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.ai.RolloutEvaluator
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fin de partie simulée par l'IA (CineClap/05-architecture/plan-ia.md, lot 2). Règles : salles.md, regles-combat.md. */
class RolloutEvaluatorTest {
    private val cfg = Kit.config
    private val evaluator = RolloutEvaluator()

    /** Tour [turn] résolu, avec ces cartes dans la salle 0. */
    private fun after(turn: Int, effect: RoomEffect, mine: List<SeatedCard>, theirs: List<SeatedCard> = emptyList()) =
        Kit.state(turn, listOf(room(0, a = mine, b = theirs, effect = effect))).copy(phase = TurnPhase.IDLE)

    private fun margin(state: BattleState) = evaluator.margins(evaluator.playOut(state, cfg), Side.A, cfg)[0]

    private fun duel(turn: Int, effect: RoomEffect, theirAtk: Int) =
        after(turn, effect, listOf(seat(1, film("a", 0, 30))), listOf(seat(13, film("x", theirAtk, 40))))

    @Test fun remainingCombatsArePlayed() {
        // Tours 4, 5 et 6 : 30 - 3 x 5 contre 40
        assertEquals(-25.0, margin(duel(3, RoomEffect.NEUTRAL, 5)), 0.0)
    }

    @Test fun armoredCapsTheLoss() {
        assertEquals(-19.0, margin(duel(3, RoomEffect.ARMORED, 20)), 0.0)
    }

    @Test fun bigScreenDoublesTheDamage() {
        assertEquals(-40.0, margin(duel(3, RoomEffect.BIG_SCREEN, 5)), 0.0)
    }

    @Test fun matineeDelaysTheCombats() {
        assertEquals(-30.0, margin(duel(2, RoomEffect.NEUTRAL, 5)), 0.0)
        assertEquals(-25.0, margin(duel(2, RoomEffect.MATINEE, 5)), 0.0)
    }

    @Test fun boxOfficeIsReadOnAttack() {
        val s = after(5, RoomEffect.BOX_OFFICE, listOf(seat(1, film("a", 12, 30))), listOf(seat(13, film("x", 5, 60))))
        assertEquals(7.0, margin(s), 0.0)
    }

    /** regles-combat.md section 5 : le bonus des personnes double au dernier tour. */
    @Test fun lastDayDoublesThePersons() {
        val s = after(4, RoomEffect.NEUTRAL, listOf(seat(1, film("a", 0, 30)), seat(2, director("d", 6))))
        assertEquals(42.0, margin(s), 0.0)
    }

    @Test fun winningTwoRoomsScoresHigher() {
        val strong = listOf(seat(1, film("a", 0, 30)))
        val one = after(6, RoomEffect.NEUTRAL, strong).copy(phase = TurnPhase.FINISHED)
        val two = Kit.state(6, listOf(room(0, a = strong), room(1, a = listOf(seat(2, film("b", 0, 30))))))
            .copy(phase = TurnPhase.FINISHED)
        assertTrue(evaluator.evaluate(two, Side.A, cfg) > evaluator.evaluate(one, Side.A, cfg))
    }
}
