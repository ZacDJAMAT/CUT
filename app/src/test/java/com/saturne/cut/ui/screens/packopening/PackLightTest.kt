package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.screens.packopening.components.sealed.ChromeLight
import com.saturne.cut.ui.screens.packopening.components.sealed.SPOTLIGHT_UNIFORM_COUNT
import com.saturne.cut.ui.screens.packopening.components.sealed.packIridescence
import com.saturne.cut.ui.screens.packopening.components.sealed.packLightColors
import com.saturne.cut.ui.screens.packopening.components.sealed.spotlightUniforms
import com.saturne.cut.ui.theme.toPalette
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PackLightTest {

    private val visible = listOf(CardRarity.COMMON, CardRarity.RARE, CardRarity.EPIC)

    @Test
    fun hiddenRaritiesAreIndistinguishable() {
        assertEquals(ChromeLight, packLightColors(CardRarity.MYTHIC))
        assertEquals(ChromeLight, packLightColors(CardRarity.LEGENDARY))
        assertArrayEquals(spotlightUniforms(CardRarity.MYTHIC), spotlightUniforms(CardRarity.LEGENDARY), 0f)
        assertEquals(1f, packIridescence(CardRarity.MYTHIC))
        assertEquals(packIridescence(CardRarity.MYTHIC), packIridescence(CardRarity.LEGENDARY))
    }

    @Test
    fun visibleRaritiesUseTheirPaletteWithoutIridescence() {
        visible.forEach { rarity ->
            val palette = rarity.toPalette()
            val uniforms = spotlightUniforms(rarity)
            assertEquals(SPOTLIGHT_UNIFORM_COUNT, uniforms.size)
            assertArrayEquals(floatArrayOf(palette.accent.red, palette.accent.green, palette.accent.blue), uniforms.copyOfRange(0, 3), 0f)
            assertArrayEquals(floatArrayOf(palette.background.red, palette.background.green, palette.background.blue), uniforms.copyOfRange(3, 6), 0f)
            assertEquals(0f, uniforms.last())
            assertFalse(uniforms.contentEquals(spotlightUniforms(CardRarity.MYTHIC)))
        }
    }

    @Test
    fun uniformsFollowTheDocumentedOrder() {
        val uniforms = spotlightUniforms(ChromeLight, iridescence = 1f)
        assertEquals(SPOTLIGHT_UNIFORM_COUNT, uniforms.size)
        assertEquals(ChromeLight.rayB.blue, uniforms[11])
        assertEquals(1f, uniforms[12])
    }
}
