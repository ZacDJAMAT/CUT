package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.fixtures.TestDecks
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationSpec
import org.junit.Assert.*
import org.junit.Test

/** CineClap/05-architecture/architecture.md : simulations d'équilibrage déterministes. */
class BatchSimulatorTest {
    private fun spec(games: Int = 40, seed: Long = 5, mirror: Boolean = true) = SimulationSpec(
        games, seed, TestDecks.PALIER_1, TestDecks.FULL_CURVE, GreedyAi(), RandomAi, Kit.config, mirror,
    )

    @Test fun ratesAreInUnitInterval() {
        val r = BatchSimulator.run(spec())
        assertTrue(r.rates().isNotEmpty())
        r.rates().forEach { assertTrue("taux hors [0,1] : $it", it in 0.0..1.0) }
    }

    @Test fun sameSeed_sameReport() {
        assertEquals(BatchSimulator.run(spec()), BatchSimulator.run(spec()))
    }

    @Test fun mirrorDoublesGames() {
        assertEquals(80, BatchSimulator.run(spec(40, mirror = true)).games)
        assertEquals(40, BatchSimulator.run(spec(40, mirror = false)).games)
    }

    @Test fun everyGameHasAnOutcome() {
        val r = BatchSimulator.run(spec())
        assertEquals(r.games, r.wins1 + r.wins2 + r.draws)
    }

    @Test fun formatIsNotBlank() {
        assertTrue(BatchSimulator.run(spec(5)).format().contains("Parties"))
    }
}
