package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.ui.screens.packopening.components.sealed.CUT_AUTO_FINISH_FRACTION
import com.saturne.cut.ui.screens.packopening.components.sealed.CUT_TICK_FRACTION
import com.saturne.cut.ui.screens.packopening.components.sealed.CutEvent
import com.saturne.cut.ui.screens.packopening.components.sealed.CutTracker
import com.saturne.cut.ui.screens.packopening.components.sealed.START_ZONE_FRACTION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor

class CutTrackerTest {

    @Test
    fun startInTheMiddleIsRefused() {
        val tracker = CutTracker()
        assertFalse(tracker.start(0.5f))
        assertFalse(tracker.start(START_ZONE_FRACTION + 0.01f))
        assertFalse(tracker.start(1f - START_ZONE_FRACTION - 0.01f))
        assertFalse(tracker.isCutting)
        assertEquals(CutEvent.None, tracker.move(0.95f, onLine = true))
    }

    @Test
    fun startNearAnEdgeIsAcceptedAndFixesTheDirection() {
        val left = CutTracker()
        assertTrue(left.start(0.05f))
        assertFalse(left.fromRight)
        assertEquals(0.05f, left.progress, EPS)

        val right = CutTracker()
        assertTrue(right.start(0.95f))
        assertTrue(right.fromRight)
        assertEquals(0.05f, right.progress, EPS)
    }

    @Test
    fun progressFollowsTheFingerBothWays() {
        val tracker = CutTracker()
        tracker.start(0.1f)
        tracker.move(0.5f, onLine = true)
        tracker.move(0.3f, onLine = true)
        assertEquals(0.3f, tracker.progress, EPS)
        assertTrue(tracker.isCutting)
        // Revenir jusqu'au bord de départ referme tout sans changer le sens
        tracker.move(0f, onLine = true)
        assertEquals(0f, tracker.progress, EPS)
        assertEquals(CutEvent.Completed, tracker.move(0.95f, onLine = true))
        assertFalse(tracker.fromRight)
    }

    @Test
    fun rightToLeftMirrorsLeftToRight() {
        val left = CutTracker().apply { start(0.1f) }
        val right = CutTracker().apply { start(0.9f) }
        for (step in 1..5) {
            // Loin des paliers de vibration, pour ne pas dépendre des arrondis de 1 - x
            val x = 0.12f + step * 0.1f
            assertEquals(left.move(x, onLine = true), right.move(1f - x, onLine = true))
            assertEquals(left.progress, right.progress, EPS)
        }
    }

    @Test
    fun leavingTheLineLosesTheCutButKeepsItsProgressToCloseIt() {
        val tracker = CutTracker()
        tracker.start(0.1f)
        tracker.move(0.6f, onLine = true)
        assertEquals(CutEvent.Lost, tracker.move(0.65f, onLine = false))
        assertFalse(tracker.isCutting)
        // La progression reste pour que le rabat se referme depuis là où il était
        assertEquals(0.6f, tracker.progress, EPS)
        assertEquals(CutEvent.None, tracker.move(0.65f, onLine = true))
        tracker.reset()
        assertEquals(0f, tracker.progress)
    }

    @Test
    fun completesExactlyAtTheThreshold() {
        val tracker = CutTracker()
        tracker.start(0.1f)
        assertTrue(tracker.move(CUT_AUTO_FINISH_FRACTION - 0.001f, onLine = true) != CutEvent.Completed)
        assertEquals(CutEvent.Completed, tracker.move(CUT_AUTO_FINISH_FRACTION, onLine = true))
        assertFalse(tracker.isCutting)
        assertEquals(CutEvent.None, tracker.move(1f, onLine = true))
    }

    @Test
    fun oneTickPerStepOfProgress() {
        val tracker = CutTracker()
        tracker.start(0f)
        var ticks = 0
        var x = 0f
        while (x < CUT_AUTO_FINISH_FRACTION - 0.02f) {
            x += 0.01f
            if (tracker.move(x, onLine = true) == CutEvent.Tick) ticks++
            assertEquals(floor(tracker.progress / CUT_TICK_FRACTION).toInt(), ticks)
        }
    }

    @Test
    fun goingBackThenForwardTicksAgain() {
        val tracker = CutTracker()
        tracker.start(0f)
        tracker.move(0.16f, onLine = true)
        tracker.move(0.31f, onLine = true)
        tracker.move(0.1f, onLine = true)
        assertEquals(CutEvent.Tick, tracker.move(0.16f, onLine = true))
    }

    @Test
    fun aNewCutAfterALossStartsFromZeroTicks() {
        val tracker = CutTracker()
        tracker.start(0f)
        tracker.move(0.4f, onLine = true)
        tracker.move(0.4f, onLine = false)
        assertTrue(tracker.start(0.98f))
        assertTrue(tracker.fromRight)
        assertEquals(CutEvent.Tick, tracker.move(0.8f, onLine = true))
    }

    private companion object {
        const val EPS = 0.0001f
    }
}
