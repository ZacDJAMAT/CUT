package com.saturne.cut.ui.screens.packopening

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.saturne.cut.ui.screens.packopening.components.sealed.CutTracker
import com.saturne.cut.ui.screens.packopening.components.sealed.CUT_LINE_FRACTION
import com.saturne.cut.ui.screens.packopening.components.sealed.PackGeometry
import com.saturne.cut.ui.screens.packopening.components.sealed.START_ZONE_FRACTION
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Géométrie du sachet, en dp (densité 1) : largeurs d'écran courantes × zones du geste « retour ». */
class PackGeometryTest {

    private fun geometry(
        widthDp: Float,
        gestureInsetDp: Float,
        heightDp: Float = 800f,
        referenceHeightDp: Float = heightDp,
        restingBottomInsetDp: Float = 0f,
    ): Pair<PackGeometry, Float> {
        // Même règle que la vue : max(geste, 32 dp) + 16 dp
        val sideSafe = maxOf(gestureInsetDp, 32f) + 16f
        val geometry = PackGeometry(
            container = Size(widthDp, heightDp),
            referenceHeight = referenceHeightDp,
            pack = Size(PACK_W, PACK_H),
            sideSafePx = sideSafe,
            startTolerancePx = 40f,
            keepTolerancePx = 70f,
            maxExclusionHeightPx = 200f,
            restingBottomInsetPx = restingBottomInsetDp,
        )
        return geometry to sideSafe
    }

    private fun forEachScreen(block: (PackGeometry, Float, Float) -> Unit) {
        for (width in listOf(320f, 360f, 411f, 480f)) {
            for (inset in listOf(0f, 24f, 40f)) {
                val (geometry, sideSafe) = geometry(width, inset)
                block(geometry, sideSafe, width)
            }
        }
    }

    @Test
    fun focusedPackAndLineStayOutOfTheBackGestureZones() {
        forEachScreen { geometry, sideSafe, width ->
            val mouth = geometry.mouthWidth(focus = 1f)
            val left = (width - mouth) / 2f
            assertTrue("bord gauche à $width dp", left >= sideSafe - EPS)
            assertTrue("bord droit à $width dp", width - (left + mouth) >= sideSafe - EPS)
            assertTrue(geometry.focusScale <= 1.12f + EPS)
        }
    }

    @Test
    fun startZonesReachTheScreenEdges() {
        forEachScreen { geometry, _, width ->
            val lineY = geometry.lineScreenY(focus = 1f, bob = 0f)
            val mouth = geometry.mouthWidth(focus = 1f)
            val left = (width - mouth) / 2f
            val leftZone = geometry.probe(Offset(left + mouth * START_ZONE_FRACTION / 2f, lineY), focus = 1f, bob = 0f)
            val rightZone = geometry.probe(Offset(left + mouth * (1f - START_ZONE_FRACTION / 2f), lineY), focus = 1f, bob = 0f)
            assertTrue(leftZone.canStart && leftZone.xFraction in 0f..START_ZONE_FRACTION)
            assertTrue(rightZone.canStart && rightZone.xFraction in 1f - START_ZONE_FRACTION..1f)
            // À côté du sachet, jusqu'au bord de l'écran : le départ reste accepté, du bon côté
            val outerLeft = geometry.probe(Offset(0f, lineY), focus = 1f, bob = 0f)
            val outerRight = geometry.probe(Offset(width, lineY), focus = 1f, bob = 0f)
            assertTrue(outerLeft.canStart && CutTracker().start(outerLeft.xFraction))
            assertTrue(outerRight.canStart && CutTracker().apply { start(outerRight.xFraction) }.fromRight)
        }
    }

    @Test
    fun exclusionBandCoversTheLineWithinAndroidLimit() {
        forEachScreen { geometry, _, width ->
            val band = geometry.exclusionBand()
            val lineY = geometry.lineScreenY(focus = 1f, bob = 0f)
            assertTrue(band.height <= 200f + EPS)
            assertEquals(0f, band.left, EPS)
            assertEquals(width, band.right, EPS)
            assertEquals(lineY, band.center.y, EPS)
        }
    }

    @Test
    fun cutLineIsAtTheTopOfTheCenteredPack() {
        val (geometry, _) = geometry(widthDp = 411f, gestureInsetDp = 0f)
        assertEquals(400f - PACK_H / 2f + CUT_LINE_FRACTION * PACK_H, geometry.lineScreenY(focus = 0f, bob = 0f), EPS)
    }

    @Test
    fun probeKeepsAndLosesTheLine() {
        val (geometry, _) = geometry(widthDp = 411f, gestureInsetDp = 0f)
        val lineY = geometry.lineScreenY(focus = 1f, bob = 0f)
        assertEquals(0.5f, geometry.probe(Offset(205.5f, lineY), focus = 1f, bob = 0f).xFraction, EPS)
        val drifting = geometry.probe(Offset(205.5f, lineY + 60f), focus = 1f, bob = 0f)
        assertFalse(drifting.canStart)
        assertTrue(drifting.isOnLine)
        assertFalse(geometry.probe(Offset(205.5f, lineY + 80f), focus = 1f, bob = 0f).isOnLine)
    }

    @Test
    fun flapExitLeavesTheScreenOnTheRight() {
        forEachScreen { geometry, _, width ->
            val scale = geometry.scale(focus = 1f)
            val exit = geometry.flapExit(focus = 1f)
            val flapLeftOnScreen = (width - PACK_W * scale) / 2f + exit.x * scale
            assertTrue(flapLeftOnScreen > width)
            assertTrue(exit.y < 0f)
        }
    }

    @Test
    fun spotlightComesFromAboveOntoTheMouth() {
        val (geometry, _) = geometry(widthDp = 411f, gestureInsetDp = 0f)
        assertTrue(geometry.lamp.y < 0f)
        assertEquals(geometry.lamp.x, geometry.spotTarget.x, EPS)
        assertEquals(geometry.lineScreenY(focus = 1f, bob = 0f), geometry.spotTarget.y, EPS)
    }

    /** La barre de navigation qui disparaît à l'approche agrandit le conteneur par le bas : rien ne doit bouger. */
    @Test
    fun packStaysPutWhenTheContainerGrowsFromTheBottom() {
        val (before, _) = geometry(widthDp = 411f, gestureInsetDp = 0f, heightDp = 800f)
        val (after, _) = geometry(widthDp = 411f, gestureInsetDp = 0f, heightDp = 880f, referenceHeightDp = 800f)
        for (focus in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            for (bob in listOf(-3f, 0f, 3f)) {
                assertEquals(before.translationY(focus, bob), after.translationY(focus, bob), EPS)
                assertEquals(before.lineScreenY(focus, bob), after.lineScreenY(focus, bob), EPS)
                val inside = Offset(205f, before.centerY(focus, bob))
                assertEquals(before.contains(inside, focus, bob), after.contains(inside, focus, bob))
                val onLine = Offset(205f, before.lineScreenY(focus, bob) + 30f)
                assertEquals(before.probe(onLine, focus, bob).isOnLine, after.probe(onLine, focus, bob).isOnLine)
            }
        }
        assertEquals(before.exclusionBand().top, after.exclusionBand().top, EPS)
        assertEquals(before.lamp, after.lamp)
        assertEquals(before.spotTarget, after.spotTarget)
        assertEquals(before.instructionY, after.instructionY, EPS)
    }

    @Test
    fun translationPlacesATopAlignedPackOnItsCenter() {
        val (geometry, _) = geometry(widthDp = 411f, gestureInsetDp = 0f)
        // Posé en haut, le centre de mise en page du sachet est à mi-hauteur du sachet
        assertEquals(geometry.centerY(focus = 0f, bob = 0f), PACK_H / 2f + geometry.translationY(focus = 0f, bob = 0f), EPS)
        assertEquals(400f, geometry.centerY(focus = 0f, bob = 0f), EPS)
    }

    @Test
    fun tapOutsideThePackIsDetected() {
        val (geometry, _) = geometry(widthDp = 411f, gestureInsetDp = 0f)
        assertTrue(geometry.contains(Offset(205f, 400f), focus = 0f, bob = 0f))
        assertFalse(geometry.contains(Offset(20f, 400f), focus = 0f, bob = 0f))
    }

    @Test
    fun barMovesOnlyTheRestingPosition() {
        val (plain) = geometry(widthDp = 411f, gestureInsetDp = 24f)
        val (withBar) = geometry(widthDp = 411f, gestureInsetDp = 24f, restingBottomInsetDp = BAR_DP)
        // Au repos : centré dans la place laissée au-dessus de la barre
        assertEquals((800f - BAR_DP) / 2f, withBar.centerY(focus = 0f, bob = 0f), EPS)
        // Approché : ligne, lampe et bande d'exclusion strictement identiques
        assertEquals(plain.lineScreenY(focus = 1f, bob = 0f), withBar.lineScreenY(focus = 1f, bob = 0f), EPS)
        assertEquals(plain.lamp, withBar.lamp)
        assertEquals(plain.spotTarget, withBar.spotTarget)
        assertEquals(plain.exclusionBand(), withBar.exclusionBand())
    }

    @Test
    fun restingPackTopStaysInsideAShortContainer() {
        // 360 × 640 dp : environ 480 dp sous l'en-tête, la barre ne peut pas pousser le sachet au-dessus du haut
        val (geometry) = geometry(widthDp = 360f, gestureInsetDp = 24f, heightDp = 480f, restingBottomInsetDp = BAR_DP)
        assertEquals(0f, geometry.translationY(focus = 0f, bob = 0f), EPS)
    }

    private companion object {
        const val PACK_W = 270f
        const val PACK_H = 465f
        const val EPS = 0.01f
        const val BAR_DP = 76f
    }
}
