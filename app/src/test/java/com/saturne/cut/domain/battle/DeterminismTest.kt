package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.fixtures.TestDecks
import com.saturne.cut.domain.battle.sim.GameRunner
import org.junit.Assert.*
import org.junit.Test

/** CineClap/05-architecture/architecture.md : moteur déterministe, Random injecté. */
class DeterminismTest {
    private fun play(seed: Long, sink: ListSink) = GameRunner.play(
        TestDecks.PALIER_1, TestDecks.FULL_CURVE, RandomAi, RandomAi,
        Kit.config.copy(enabledRoomEffects = com.saturne.cut.domain.battle.model.RoomEffect.entries.toSet()), seed, sink,
    )

    @Test fun sameSeed_sameStateAndEvents() {
        val s1 = ListSink(); val s2 = ListSink()
        assertEquals(play(7, s1), play(7, s2))
        assertEquals(s1.events, s2.events)
        assertTrue(s1.events.isNotEmpty())
    }

    @Test fun differentSeeds_giveVariety() {
        val finals = (1L..100L).map { play(it, ListSink()).toString() }.toSet()
        assertTrue("seulement ${finals.size} parties distinctes", finals.size > 20)
    }
}
