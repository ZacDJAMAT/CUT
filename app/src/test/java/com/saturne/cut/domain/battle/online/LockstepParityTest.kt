package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Deux appareils simulés, l'hôte sur l'état canonique, l'invité en miroir, chacun avec son IA et son hasard : à chaque
 * tour, ils doivent avoir le même état canonique et la même empreinte, jusqu'à la même fin.
 */
class LockstepParityTest {
    private fun aiFor(index: Long): BattleAi = when (Math.floorMod(index, 3L)) {
        0L -> GreedyAi()
        1L -> SmartAi()
        else -> RandomAi
    }

    @Test fun twoDevices_stayInStep_onEveryTurn_untilTheSameEnd() {
        var picks = 0
        var moves = 0
        val winners = HashSet<String>()
        for (seed in 1L..GAMES) {
            val config = OnlineKit.configFor(seed)
            val (deckA, deckB) = OnlineKit.deckPair(seed)
            val host = OnlineKit.Device(Seat.HOST, aiFor(seed), Random(seed * 31 + 1), config)
            val guest = OnlineKit.Device(Seat.GUEST, aiFor(seed + 1), Random(seed * 31 + 2), config)
            // Chaque appareil calcule la donne de son côté
            host.start(LockstepResolver.start(deckA.cards, deckB.cards, config, seed))
            guest.start(LockstepResolver.start(deckA.cards, deckB.cards, config, seed))
            while (host.canonical.phase == TurnPhase.PLANNING) {
                val turn = host.canonical.turn
                val where = "graine $seed, tour $turn"
                assertEquals(where, host.canonical, guest.canonical)
                val hostTurn = host.play()
                val guestTurn = guest.play()
                assertEquals(where, hostTurn.digest, guestTurn.digest)
                val onHost = host.resolve(hostTurn, guestTurn)
                val onGuest = guest.resolve(hostTurn, guestTurn)
                assertTrue("$where : $onHost", onHost is LockstepResolver.Step.Resolved)
                assertEquals(where, onHost, onGuest)
            }
            assertEquals(TurnPhase.FINISHED, guest.canonical.phase)
            assertEquals(StateDigest.of(host.canonical), StateDigest.of(guest.canonical))
            val outcome = checkNotNull(host.canonical.outcome) { "graine $seed : partie sans issue" }
            // L'invité voit la même fin, de son côté de la table
            assertEquals(outcome.mirrored(), guest.local.outcome)
            winners += (outcome as? GameOutcome.Win)?.winner?.name ?: "nul"
            picks += host.picks + guest.picks
            moves += host.moves + guest.moves
        }
        assertTrue("aucun choix de Rushes transporté", picks > 0)
        assertTrue("aucun déplacement transporté", moves > 0)
        assertTrue("toujours le même vainqueur : $winners", winners.containsAll(listOf("A", "B")))
    }

    private companion object {
        const val GAMES = 200L
    }
}
