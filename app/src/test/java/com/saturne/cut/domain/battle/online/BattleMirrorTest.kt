package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Miroir de l'invité : involutif, et sans effet sur ce que le moteur accepte ou choisit pour un camp. */
class BattleMirrorTest {
    /** États ouverts (avant les choix des Rushes) et événements de vraies parties. */
    private class Sample(val config: BattleConfig, val opened: List<BattleState>, val all: List<BattleState>, val events: List<BattleEvent>)

    private val samples: List<Sample> by lazy {
        (1L..GAMES).map { seed ->
            val config = OnlineKit.configFor(seed)
            val (deckA, deckB) = OnlineKit.deckPair(seed)
            val sink = ListSink()
            val random = Random(seed)
            val started = LockstepResolver.start(deckA.cards, deckB.cards, config, seed, sink)
            val opened = ArrayList<BattleState>()
            val all = arrayListOf(started.opening)
            var state = started.state
            while (state.phase == TurnPhase.PLANNING) {
                opened += state
                val ai = if (seed % 2 == 0L) GreedyAi() else RandomAi
                val pickA = state.playerA.rushes.firstOrNull()?.instanceId
                val pickB = state.playerB.rushes.lastOrNull()?.instanceId
                val planA = ai.plan(PlayerView.of(state, Side.A, config), random)
                val planB = ai.plan(PlayerView.of(state, Side.B, config), random)
                val digest = StateDigest.of(state)
                val step = LockstepResolver.resolve(state, OnlineTurn(planA, pickA, digest), OnlineTurn(planB, pickB, digest), config, sink)
                step as LockstepResolver.Step.Resolved
                all += listOf(step.ready, step.beforeTurnStart, step.state)
                state = step.state
            }
            Sample(config, opened, all, sink.events.toList())
        }
    }

    @Test fun stateMirror_isAnInvolution_andSwapsTheSides() {
        var finished = 0
        for (sample in samples) for (state in sample.all) {
            assertEquals(state, state.mirrored().mirrored())
            val mirrored = state.mirrored()
            assertEquals(state.playerA, mirrored.playerB)
            assertEquals(state.rooms.map { it.seatsB }, mirrored.rooms.map { it.seatsA })
            val outcome = state.outcome ?: continue
            finished++
            assertEquals(outcome, outcome.mirrored().mirrored())
            assertEquals(outcome.mirrored(), mirrored.outcome)
            assertEquals(outcome.captures.totalPvA, outcome.mirrored().captures.totalPvB)
        }
        assertTrue(finished > 0)
    }

    @Test fun eventMirror_isAnInvolution() {
        val kinds = HashSet<String>()
        var swapped = 0
        for (sample in samples) for (event in sample.events) {
            assertEquals(event, event.mirrored().mirrored())
            if (event.mirrored() != event) swapped++
            kinds += event::class.simpleName!!
        }
        assertTrue("trop peu de sortes d'événements : $kinds", kinds.size >= 15)
        assertTrue(swapped > 0)
    }

    /** Ce que l'invité valide sur son état en miroir (camp A) est ce que le moteur validera pour le camp B, et inversement. */
    @Test fun validateOnTheMirror_matchesTheOtherSide() {
        val random = Random(7)
        var refused = 0
        var checked = 0
        for (sample in samples) for (state in sample.opened) {
            val mirrored = state.mirrored()
            for (plan in plansFor(state, sample.config, random)) {
                val forB = MoveValidator.validate(state, Side.B, plan, sample.config)
                assertEquals(forB, MoveValidator.validate(mirrored, Side.A, plan, sample.config))
                assertEquals(MoveValidator.validate(state, Side.A, plan, sample.config), MoveValidator.validate(mirrored, Side.B, plan, sample.config))
                if (forB != null) refused++
                checked++
            }
        }
        assertTrue("aucun plan refusé : le test ne compare que des plans légaux", refused > 0)
        assertTrue(checked > refused)
    }

    @Test fun rushesOnTheMirror_matchTheOtherSide_andTheirOrderDoesNotMatter() {
        var offered = 0
        for (sample in samples) for (state in sample.opened) {
            val idsA = state.playerA.rushes.map { it.instanceId }
            val idsB = state.playerB.rushes.map { it.instanceId }
            for (id in idsB + INVALID_ID) {
                assertEquals(BattleEngine.chooseRushes(state, Side.B, id), BattleEngine.chooseRushes(state.mirrored(), Side.A, id).mirrored())
            }
            for (a in idsA + INVALID_ID) for (b in idsB + INVALID_ID) {
                val aFirst = BattleEngine.chooseRushes(BattleEngine.chooseRushes(state, Side.A, a), Side.B, b)
                val bFirst = BattleEngine.chooseRushes(BattleEngine.chooseRushes(state, Side.B, b), Side.A, a)
                assertEquals(aFirst, bFirst)
            }
            offered += idsA.size + idsB.size
        }
        assertTrue("aucun Rushes proposé dans les parties d'essai", offered > 0)
    }

    /** Le miroir change bien l'état (sinon les tests ci-dessus ne prouveraient rien). */
    @Test fun mirrorOfAState_isNotTheState() {
        for (sample in samples) for (state in sample.opened) assertNotEquals(state, state.mirrored())
    }

    /** Plans des IA pour les deux camps, puis des plans tirés au hasard, souvent illégaux. */
    private fun plansFor(state: BattleState, config: BattleConfig, random: Random): List<TurnPlan> {
        val ids = (state.playerA.hand + state.playerB.hand).map { it.instanceId } + state.rooms.flatMap { r -> (r.seatsA + r.seatsB).map { it.card.instanceId } }
        val randomPlans = List(4) {
            TurnPlan(
                placements = List(random.nextInt(4)) { PlaceCard(ids.random(random), random.nextInt(-1, config.roomCount + 1)) },
                moves = List(random.nextInt(2)) { MoveCard(ids.random(random), random.nextInt(config.roomCount)) },
            )
        }
        return listOf(
            GreedyAi().plan(PlayerView.of(state, Side.A, config), random),
            GreedyAi().plan(PlayerView.of(state, Side.B, config), random),
            RandomAi.plan(PlayerView.of(state, Side.B, config), random),
        ) + randomPlans
    }

    private companion object {
        const val GAMES = 40L
        /** Une carte jamais proposée aux Rushes. */
        const val INVALID_ID = 999
    }
}
