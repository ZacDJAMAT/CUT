package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reprise d'une partie en ligne : rejouer les coups reçus redonne l'état atteint, et détecte coups invalides et divergences. */
class ReplayTest {
    private class Recorded(val deckA: List<CardDef>, val deckB: List<CardDef>, val config: BattleConfig, val seed: Long) {
        val turns = ArrayList<Pair<OnlineTurn, OnlineTurn>>()
        /** État atteint après chaque tour (index 0 : le tour 1 ouvert). */
        val states = ArrayList<BattleState>()
    }

    private fun record(seed: Long): Recorded {
        val (a, b) = OnlineKit.deckPair(seed)
        val config = OnlineKit.configFor(seed)
        val game = Recorded(a.cards, b.cards, config, seed)
        var state = LockstepResolver.start(a.cards, b.cards, config, seed).state
        game.states += state
        while (state.phase == TurnPhase.PLANNING) {
            val digest = StateDigest.of(state)
            val (pickA, planA) = OnlineKit.scriptedTurn(state, config)
            val (pickB, planB) = OnlineKit.scriptedTurn(state.mirrored(), config)
            val turns = OnlineTurn(planA, pickA, digest) to OnlineTurn(planB, pickB, digest)
            state = (LockstepResolver.resolve(state, turns.first, turns.second, config) as LockstepResolver.Step.Resolved).state
            game.turns += turns
            game.states += state
        }
        return game
    }

    private fun Recorded.replay(turns: List<Pair<OnlineTurn, OnlineTurn>>) = LockstepResolver.replay(deckA, deckB, config, seed, turns)

    @Test fun replayingEveryPrefix_reachesTheSameState() {
        for (seed in listOf(3L, 4L, 8L, 21L)) {
            val game = record(seed)
            for (done in 0..game.turns.size) {
                assertEquals("graine $seed, $done tours", LockstepResolver.Replay.Reached(game.states[done]), game.replay(game.turns.take(done)))
            }
            assertEquals(TurnPhase.FINISHED, game.states.last().phase)
        }
    }

    @Test fun aWrongDigest_isADesync_atItsTurn() {
        val game = record(5)
        val turns = game.turns.toMutableList()
        turns[1] = turns[1].first to turns[1].second.copy(digest = "0000000000000000")
        assertEquals(LockstepResolver.Replay.Desync(2), game.replay(turns))
    }

    @Test fun anIllegalMove_endsTheGame_againstItsAuthor() {
        val game = record(6)
        val turns = game.turns.toMutableList()
        // L'invité pose une carte qui n'est pas dans sa main
        turns[2] = turns[2].first to turns[2].second.copy(plan = TurnPlan(listOf(PlaceCard(UNKNOWN_ID, 0))))
        assertEquals(LockstepResolver.Replay.Ended(3, Side.B), game.replay(turns))
        // Hors bornes : salle inexistante, côté hôte
        turns[2] = game.turns[2].first.copy(plan = TurnPlan(listOf(PlaceCard(game.states[2].playerA.hand.first().instanceId, 99)))) to game.turns[2].second
        assertEquals(LockstepResolver.Replay.Ended(3, Side.A), game.replay(turns))
    }

    /** Un choix hors des cartes proposées vaut une absence de choix : le moteur choisit d'office, pareil partout. */
    @Test fun aRushesPickOutsideTheOffer_isLikeNoPick() {
        var offered = 0
        for (seed in listOf(4L, 8L, 12L, 16L)) {
            val game = record(seed)
            for ((i, turn) in game.turns.withIndex()) {
                val opened = game.states[i]
                val (a, b) = turn
                val none = LockstepResolver.resolve(opened, a.copy(rushesPick = null), b.copy(rushesPick = null), game.config)
                val odd = LockstepResolver.resolve(opened, a.copy(rushesPick = UNKNOWN_ID), b.copy(rushesPick = -1), game.config)
                assertTrue(odd is LockstepResolver.Step.Resolved)
                assertEquals("graine $seed, tour ${i + 1}", none, odd)
                offered += opened.playerA.rushes.size + opened.playerB.rushes.size
            }
        }
        assertTrue("aucun Rushes proposé : le test ne prouve rien", offered > 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun resolvingAClosedTurn_isAProgrammingError() {
        val game = record(3)
        val (a, b) = game.turns[0]
        LockstepResolver.resolve(game.states.last(), a, b, game.config)
    }

    private companion object {
        /** Aucun exemplaire ne porte cet id (camps : 0 à 23, jetons : à partir de 100). */
        const val UNKNOWN_ID = 50
    }
}
