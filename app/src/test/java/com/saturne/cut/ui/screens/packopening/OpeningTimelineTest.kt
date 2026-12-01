package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.BODY_DROP_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.BODY_DROP_START_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.DIM_RELEASE_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.DIM_RELEASE_START_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.FLAP_FLIGHT_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.FLAP_START_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.FLASH_GROW_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.FLASH_THIN_END_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.OPENING_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.RIM_GLOW_PEAK_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.SPOT_FADE_END_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.SPOT_FADE_START_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.SPOT_RISE_END_MS
import com.saturne.cut.ui.screens.packopening.components.sealed.OpeningTimeline.SPOT_RISE_START_MS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OpeningTimelineTest {

    private val windows: List<(Float) -> Float> = listOf(
        OpeningTimeline::flashGrow, OpeningTimeline::flashThin, OpeningTimeline::dimRelease,
        OpeningTimeline::flapFlight, OpeningTimeline::rimGlow, OpeningTimeline::bodyWobble,
        OpeningTimeline::spotRise, OpeningTimeline::spotStrength, OpeningTimeline::bodyDrop,
    )

    @Test
    fun everyWindowStaysWithinZeroAndOne() {
        for (ms in -100..OPENING_MS + 100 step 5) {
            windows.forEach { window -> assertTrue(window(ms.toFloat()) in 0f..1f) }
        }
    }

    @Test
    fun stepsAreOrdered() {
        assertTrue(FLASH_GROW_MS < FLASH_THIN_END_MS)
        assertTrue(DIM_RELEASE_START_MS >= FLASH_GROW_MS)
        assertTrue(SPOT_RISE_START_MS < SPOT_RISE_END_MS && SPOT_RISE_END_MS < SPOT_FADE_START_MS)
        assertTrue(SPOT_FADE_START_MS < SPOT_FADE_END_MS && SPOT_FADE_END_MS <= OPENING_MS)
    }

    @Test
    fun flashGrowsThenThins() {
        assertEquals(1f, OpeningTimeline.flashGrow(FLASH_GROW_MS.toFloat()))
        assertEquals(0f, OpeningTimeline.flashThin(FLASH_GROW_MS.toFloat()))
        assertEquals(1f, OpeningTimeline.flashThin(FLASH_THIN_END_MS.toFloat()))
    }

    @Test
    fun scrimIsGoneJustAfterTheFlashPeak() {
        assertEquals(0f, OpeningTimeline.dimRelease(FLASH_GROW_MS.toFloat()))
        assertEquals(1f, OpeningTimeline.dimRelease((DIM_RELEASE_START_MS + DIM_RELEASE_MS).toFloat()))
    }

    @Test
    fun flapIsGoneBeforeTheBodyDrops() {
        assertTrue(FLAP_START_MS + FLAP_FLIGHT_MS <= BODY_DROP_START_MS)
        assertEquals(1f, OpeningTimeline.flapFlight(BODY_DROP_START_MS.toFloat()))
        assertEquals(0f, OpeningTimeline.bodyDrop(BODY_DROP_START_MS.toFloat()))
    }

    @Test
    fun bodyLeavesBeforeTheEnd() {
        assertTrue(BODY_DROP_START_MS + BODY_DROP_MS <= OPENING_MS)
        assertEquals(1f, OpeningTimeline.bodyDrop(OPENING_MS.toFloat()))
    }

    @Test
    fun lightPeaksThenFadesOut() {
        assertEquals(1f, OpeningTimeline.rimGlow(RIM_GLOW_PEAK_MS.toFloat()), 0.001f)
        assertEquals(1f, OpeningTimeline.spotStrength(SPOT_FADE_START_MS.toFloat()), 0.001f)
        assertEquals(0f, OpeningTimeline.spotStrength(OPENING_MS.toFloat()), 0.001f)
        assertEquals(0f, OpeningTimeline.spotStrength(SPOT_RISE_START_MS.toFloat()), 0.001f)
    }

    /** La première carte (souvent la moins rare) ne reste pas baignée de la couleur de la meilleure. */
    @Test
    fun spotlightIsOffOnceTheBodyHasDropped() {
        assertEquals(0f, OpeningTimeline.spotStrength((BODY_DROP_START_MS + BODY_DROP_MS).toFloat()))
        for (ms in BODY_DROP_START_MS + BODY_DROP_MS..OPENING_MS step 10) {
            assertEquals(0f, OpeningTimeline.spotStrength(ms.toFloat()))
        }
    }

    /**
     * Les fenêtres ne reçoivent que le temps : rien ne peut y dépendre de la rareté. On vérifie en plus qu'elles sont
     * déterministes (deux lectures du même instant donnent la même valeur), seule condition pour des timings identiques.
     */
    @Test
    fun timingsAreDeterministicAndRarityFree() {
        for (ms in 0..OPENING_MS step 10) {
            windows.forEach { window -> assertEquals(window(ms.toFloat()), window(ms.toFloat())) }
        }
    }
}
