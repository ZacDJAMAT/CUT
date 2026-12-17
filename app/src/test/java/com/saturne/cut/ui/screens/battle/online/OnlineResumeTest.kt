package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.online.EndReason
import com.saturne.cut.domain.battle.online.LockstepResolver
import com.saturne.cut.domain.battle.online.MatchEnd
import com.saturne.cut.domain.battle.online.OnlineKit
import com.saturne.cut.domain.battle.online.OnlineTurn
import com.saturne.cut.domain.battle.online.Seat
import com.saturne.cut.domain.battle.online.StateDigest
import com.saturne.cut.domain.battle.online.mirrored
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Rejeu d'une partie reprise ([restore]) et graine commune ([agreedSeed]). */
class OnlineResumeTest {
    private val config = RealBattleConfig.WITH_ROOMS
    private val server = FakeMatchServer("ABC234", RealDecks.all[0], RealDecks.all[1])

    /** [count] tours joués par deux joueurs scriptés, avec les empreintes de chaque ouverture. */
    private fun turns(count: Int): Pair<List<Pair<OnlineTurn, OnlineTurn>>, BattleState> {
        var state = LockstepResolver.start(server.deckA.cards, server.deckB.cards, config, server.seed).state
        val played = ArrayList<Pair<OnlineTurn, OnlineTurn>>()
        repeat(count) {
            val digest = StateDigest.of(state)
            val (pickA, planA) = OnlineKit.scriptedTurn(state, config)
            val (pickB, planB) = OnlineKit.scriptedTurn(state.mirrored(), config)
            val pair = OnlineTurn(planA, pickA, digest) to OnlineTurn(planB, pickB, digest)
            played += pair
            state = (LockstepResolver.resolve(state, pair.first, pair.second, config) as LockstepResolver.Step.Resolved).state
        }
        return played to state
    }

    private fun resume(turns: List<Pair<OnlineTurn, OnlineTurn>>, pending: OnlineTurn? = null, broken: MatchEnd? = null) =
        OnlineResume(server.setup(Seat.GUEST), turns, pending, broken)

    @Test
    fun repriseNormale_retrouveLEtatEtLeCoupEnAttente() {
        val (played, state) = turns(2)
        val pending = OnlineTurn(TurnPlan.EMPTY, null, StateDigest.of(state))
        val restored = resume(played, pending).restore(config)
        assertEquals(StateDigest.of(state), StateDigest.of(restored.state))
        assertEquals(pending, restored.pending)
        assertNull(restored.conclude)
    }

    @Test
    fun empreinteFausseAuRejeu_finSansVainqueurAuTourConcerne() {
        val (played, _) = turns(3)
        val tampered = played.toMutableList().apply { this[1] = this[1].first to this[1].second.copy(digest = "0000000000000000") }
        val restored = resume(tampered).restore(config)
        assertEquals(2 to MatchEnd(EndReason.DESYNC, null), restored.conclude)
        assertEquals(2, restored.state.turn)
        assertNull(restored.pending)
    }

    @Test
    fun coupIllisible_leFautifPerd() {
        val (played, state) = turns(1)
        val restored = resume(played, broken = MatchEnd(EndReason.INVALID_MOVE, Seat.HOST)).restore(config)
        assertEquals(state.turn to MatchEnd(EndReason.INVALID_MOVE, Seat.HOST), restored.conclude)
    }

    @Test
    fun partieJoueeJusquauBout_finAuxPointsAEcrire() {
        val (played, state) = turns(config.turns)
        val restored = resume(played).restore(config)
        val winner = (state.outcome as? GameOutcome.Win)?.winner?.let(Seat::of)
        assertEquals(config.turns to MatchEnd(EndReason.SCORE, winner), restored.conclude)
    }

    @Test
    fun graineCommune_refuseUnSecretQuiNeTientPasLEngagement() {
        val info = server.match.value!!
        assertEquals(server.seed, info.agreedSeed())
        assertNull(info.copy(hostSecret = server.guestSecret).agreedSeed())
        assertNull(info.copy(hostSecret = null).agreedSeed())
        assertNull(info.copy(rulesVersion = info.rulesVersion + 1).agreedSeed())
    }
}
