package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.ThinkingTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Délai de réflexion progressif (CineClap/05-architecture/plan-ia-boss.md, lot 4). */
class ThinkingTimeTest {
    @Test fun delayGrowsWithTheLevel() {
        val delays = DifficultyLevel.entries.map { it.thinking.minMillis }
        assertEquals(delays.sorted(), delays)
        assertEquals(delays.size, delays.toSet().size)
    }

    /** Le boss 5 réfléchit au moins 10 s, la recherche tient avant le plafond de 20 s, le joueur ayant 30 s. */
    @Test fun boss5ThinksBetween10And20Seconds() {
        val t = DifficultyLevel.FIVE.thinking
        assertTrue(t.minMillis >= 10_000)
        assertTrue(t.searchMillis in t.minMillis..ThinkingTime.MAX_MILLIS - 3_000)
        assertEquals(20_000L, ThinkingTime.MAX_MILLIS)
    }

    @Test fun lowLevelsAnswerInstantlyAndOnlyWait() {
        for (level in DifficultyLevel.entries.dropLast(1)) {
            assertEquals(0L, level.thinking.searchMillis)
            assertTrue(level.thinking.minMillis < DifficultyLevel.FIVE.thinking.minMillis)
        }
    }
}
