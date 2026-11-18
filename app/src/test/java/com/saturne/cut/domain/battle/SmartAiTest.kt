package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.Kit.film
import com.saturne.cut.domain.battle.Kit.room
import com.saturne.cut.domain.battle.Kit.seat
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.fixtures.TestDecks
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.sim.GameRunner
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/** IA tactique de simulation (CineClap/05-architecture/architecture.md, IA de simulation ; victoire : regles-combat.md section 7). */
class SmartAiTest {
    private val cfg = Kit.config

    @Test fun smartAi_plansAreAlwaysLegal_inFullGames() {
        // GameRunner lève une exception si le moteur rejette un plan.
        for (seed in 0L until 60L) {
            GameRunner.play(TestDecks.PALIER_1, TestDecks.FULL_CURVE, SmartAi(), GreedyAi(), cfg, seed)
            GameRunner.play(TestDecks.FULL_CURVE, TestDecks.PALIER_1, GreedyAi(), SmartAi(), cfg, seed)
        }
    }

    @Test fun smartAi_reinforcesContestedRoom_notLostOne_onLastTurn() {
        // Salle 0 gagnée, salle 1 perdue d'avance, salle 2 disputée (10 PV contre 12) : la carte doit aller en salle 2,
        // alors que la gloutonne la pose dans la salle de plus faible marge (salle 1).
        val hand = listOf(Kit.card(0, film("F", 1, 5, 1)))
        val rooms = listOf(
            room(0, a = listOf(seat(1, film("M1", 0, 30))), b = listOf(seat(13, film("O1", 0, 5)))),
            room(1, a = listOf(seat(2, film("M2", 0, 5))), b = listOf(seat(14, film("O2", 0, 60)))),
            room(2, a = listOf(seat(3, film("M3", 0, 10))), b = listOf(seat(15, film("O3", 0, 12)))),
        )
        val view = PlayerView.of(Kit.state(6, rooms, handA = hand, energyA = 1), Side.A, cfg)
        assertEquals(listOf(PlaceCard(0, 2)), SmartAi().plan(view, Random(1)).placements)
        assertEquals(listOf(PlaceCard(0, 1)), GreedyAi().plan(view, Random(1)).placements)
    }

    @Test fun smartAi_isDeterministic_forSameSeed() {
        val a = GameRunner.play(TestDecks.PALIER_1, TestDecks.FULL_CURVE, SmartAi(), SmartAi(), cfg, 42)
        val b = GameRunner.play(TestDecks.PALIER_1, TestDecks.FULL_CURVE, SmartAi(), SmartAi(), cfg, 42)
        assertEquals(a, b)
    }
}
