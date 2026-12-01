package com.saturne.cut.ui.screens.packopening

import androidx.compose.ui.graphics.Color
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.screens.packopening.components.animations.GROUND_BRIGHTNESS
import com.saturne.cut.ui.screens.packopening.components.animations.STROKE_BRIGHTNESS
import com.saturne.cut.ui.screens.packopening.components.animations.SYMBOL_TILE_DP_PER_PX
import com.saturne.cut.ui.screens.packopening.components.animations.symbolDuotone
import com.saturne.cut.ui.theme.toPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SymbolDuotoneTest {

    private fun Color.channels() = floatArrayOf(red, green, blue)

    @Test
    fun bothTonesKeepTheRarityHue() {
        val rarity = Color(0.3f, 0.45f, 0.64f)
        val duotone = symbolDuotone(rarity)
        rarity.channels().forEachIndexed { channel, value ->
            assertEquals(value * GROUND_BRIGHTNESS, duotone.ground.channels()[channel], 2f / 255f)
            assertEquals(value * STROKE_BRIGHTNESS, duotone.stroke.channels()[channel], 2f / 255f)
        }
    }

    @Test
    fun strokesStandOutFromTheGround() {
        val duotone = symbolDuotone(CardRarity.RARE.toPalette().background)
        duotone.stroke.channels().zip(duotone.ground.channels()).forEach { (stroke, ground) -> assertTrue(stroke > ground) }
    }

    @Test
    fun eachVisibleRarityHasItsOwnColors() {
        val strokes = listOf(CardRarity.COMMON, CardRarity.RARE, CardRarity.EPIC)
            .map { symbolDuotone(it.toPalette().background).stroke }
        assertNotEquals(strokes[0], strokes[1])
        assertNotEquals(strokes[1], strokes[2])
        assertNotEquals(strokes[0], strokes[2])
    }

    @Test
    fun tileIsShownAtThePackScale() {
        // Le dessin du pack (2528 px de haut, décodé à moitié) remplit les 465 dp de hauteur du booster fermé
        assertEquals(465f / (2528f / 2f), SYMBOL_TILE_DP_PER_PX, 1e-6f)
    }
}
