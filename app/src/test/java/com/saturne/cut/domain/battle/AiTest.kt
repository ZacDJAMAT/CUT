package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.actor
import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.GreedyAiConfig
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.catalog.TestDecks
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.sim.GameRunner
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

/** CineClap/05-architecture/architecture.md (IA de simulation) ; règles de pose de regles-combat.md section 4. */
class AiTest {
    private val cfg = Kit.config

    @Test fun randomAi_plansAreAlwaysLegal_over10000Turns() {
        var plans = 0
        val counting = BattleAi { view, random -> plans++; RandomAi.plan(view, random) }
        var seed = 0L
        // GameRunner lève une exception si le moteur rejette un plan : la légalité est donc vérifiée.
        while (plans < 10_000) {
            GameRunner.play(TestDecks.PALIER_1, TestDecks.FULL_CURVE, counting, counting, cfg, seed++)
        }
        assertTrue(plans >= 10_000)
    }

    @Test fun greedy_spendsMostEnergy_costs123With4Energy_playsOneAndThree() {
        val hand = listOf(Kit.card(0, film("F1", 1, 5, 1)), Kit.card(1, film("F2", 1, 5, 2)), Kit.card(2, film("F3", 1, 5, 3)))
        val view = PlayerView.of(Kit.state(4, handA = hand), Side.A, cfg)
        val plan = GreedyAi().plan(view, Random(1))
        assertEquals(setOf(0, 2), plan.placements.map { it.instanceId }.toSet())
    }

    @Test fun greedy_placesInRoomWithLowestPvMargin() {
        val hand = listOf(Kit.card(0, film("F1", 1, 5, 1)))
        val rooms = listOf(
            room(0, a = listOf(seat(1, film("M", 0, 10))), b = listOf(seat(13, film("O", 0, 5)))),
            room(1, b = listOf(seat(14, film("O", 0, 8)))),
            room(2, a = listOf(seat(2, film("M", 0, 5))), b = listOf(seat(15, film("O", 0, 5)))),
        )
        val view = PlayerView.of(Kit.state(1, rooms, handA = hand), Side.A, cfg)
        val plan = GreedyAi().plan(view, Random(1))
        assertEquals(listOf(PlaceCard(0, 1)), plan.placements)
    }

    @Test fun greedy_keepsPersonWhileNoAlliedFilm() {
        val hand = listOf(Kit.card(0, actor("P", 2, 1)), Kit.card(1, film("F", 1, 5, 1)))
        val view = PlayerView.of(Kit.state(3, handA = hand, energyA = 1), Side.A, cfg)
        val plan = GreedyAi().plan(view, Random(1))
        assertEquals(listOf(1), plan.placements.map { it.instanceId })
    }

    @Test fun greedy_playsPersonInRoomWithMostAlliedFilms() {
        val hand = listOf(Kit.card(0, actor("P", 2, 1)))
        val rooms = listOf(
            room(0, a = listOf(seat(1, film("M", 0, 10)))),
            room(1, a = listOf(seat(2, film("M", 0, 10)), seat(3, film("M", 0, 10)))),
        )
        val view = PlayerView.of(Kit.state(3, rooms, handA = hand, energyA = 1), Side.A, cfg)
        assertEquals(listOf(PlaceCard(0, 1)), GreedyAi().plan(view, Random(1)).placements)
    }

    @Test fun greedy_dumpsPersonsOnLastTurn() {
        val hand = listOf(Kit.card(0, actor("P", 2, 1)))
        val view = PlayerView.of(Kit.state(6, handA = hand), Side.A, cfg)
        assertEquals(1, GreedyAi().plan(view, Random(1)).placements.size)
        val strict = GreedyAi(GreedyAiConfig(dumpPersonsOnLastTurn = false))
        assertEquals(0, strict.plan(view, Random(1)).placements.size)
    }

    @Test fun view_hidesOpponentHandAndHiddenRoomEffects() {
        val s = Kit.state(1, listOf(room(0, effect = RoomEffect.IMAX, revealed = false)), handB = listOf(Kit.card(12, film("F", 1, 1))))
        val v = PlayerView.of(s, Side.A, cfg)
        assertEquals(RoomEffect.NEUTRAL, v.rooms[0].effect)
        assertFalse(v.rooms[0].revealed)
    }
}
