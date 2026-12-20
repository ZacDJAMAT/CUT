package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.ui.screens.packopening.components.sealed.BUNDLE_CUT_STAGGER_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.BUNDLE_FIRST_BEHIND_DELAY_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.BundleTimeline
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.BODY_DROP_START_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.FLASH_THIN_END_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.OPENING_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BundleTimelineTest {

    @Test
    fun singlePackIsExactlyTheOpeningTimeline() {
        val timeline = BundleTimeline(1)
        assertEquals(0, timeline.delayMs)
        assertEquals(OPENING_MS, timeline.totalMs)
        assertEquals(BODY_DROP_START_MS, timeline.openedMs)
        var ms = -100f
        while (ms <= OPENING_MS + 100f) {
            assertEquals(ms, timeline.packMs(ms, rank = 0), 0f)
            assertEquals(ms, timeline.lightMs(ms), 0f)
            ms += 7f
        }
    }

    @Test
    fun behindPacksCutOneAfterAnotherAfterTheFrontFlash() {
        assertEquals(250, BUNDLE_FIRST_BEHIND_DELAY_MS)
        assertEquals(120, BUNDLE_CUT_STAGGER_MS)
        assertTrue("le premier pack de derrière attend la fin de l'éclair du devant", BundleTimeline.behindDelayMs(1) > FLASH_THIN_END_MS)
        for (rank in 1..4) {
            assertEquals(250 + (rank - 1) * 120, BundleTimeline.behindDelayMs(rank))
        }
        val timeline = BundleTimeline(3)
        // Le pack de rang 2 commence son éclair à 370 ms
        assertEquals(0f, OpeningTimeline.flashGrow(timeline.packMs(369f, rank = 2)), 0f)
        assertTrue(OpeningTimeline.flashGrow(timeline.packMs(380f, rank = 2)) > 0f)
    }

    @Test
    fun lightAndDropWaitForTheLastCut() {
        for (count in 2..5) {
            val timeline = BundleTimeline(count)
            val lastCut = BundleTimeline.behindDelayMs(count - 1)
            assertEquals(lastCut, timeline.delayMs)
            assertEquals(OPENING_MS + lastCut, timeline.totalMs)
            assertEquals(BODY_DROP_START_MS + lastCut, timeline.openedMs)
            // Projecteur éteint tant que la dernière découpe n'est pas lancée
            assertEquals(0f, OpeningTimeline.spotStrength(timeline.lightMs(lastCut.toFloat())), 0f)
            assertEquals(0f, OpeningTimeline.bodyDrop(timeline.lightMs(timeline.openedMs.toFloat())), 0f)
        }
    }

    @Test
    fun durationsDependOnlyOnThePackCount() {
        // Aucune rareté n'entre dans la chronologie : même nombre de packs, mêmes temps
        assertEquals(BundleTimeline(4), BundleTimeline(4))
        val totals = (1..5).map { BundleTimeline(it).totalMs }
        assertEquals(totals.sorted(), totals)
        assertEquals(totals.size, totals.toSet().size)
    }
}
