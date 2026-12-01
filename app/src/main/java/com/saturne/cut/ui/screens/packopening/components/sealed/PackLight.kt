package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.ui.graphics.Color
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.screens.packopening.components.animations.PackLightColors
import com.saturne.cut.ui.theme.toPalette

/**
 * Lumière du chrome qui masque les mythiques et les légendaires avant leur animation : argent clair aux reflets
 * irisés (cyan, rose), comme le shader du chrome. Commune aux deux raretés pour ne pas trahir laquelle est dans le pack.
 */
internal val ChromeLight = PackLightColors(
    core = Color(0xFFF4F6FA),
    glow = Color(0xFF9EA3AD),
    rayA = Color(0xFFBFE6F0),
    rayB = Color(0xFFEBCDE6),
)

/** Irisation du projecteur : pleine pour le chrome, nulle pour les couleurs franches. */
private const val CHROME_IRIDESCENCE = 1f
private const val NO_IRIDESCENCE = 0f

/** Nombre de flottants rendus par [spotlightUniforms] : quatre couleurs RGB puis l'irisation. */
internal const val SPOTLIGHT_UNIFORM_COUNT = 13

/** Couleur du projecteur : celle de la meilleure carte du pack, ou le chrome si elle est cachée. */
internal fun packLightColors(bestRarity: CardRarity): PackLightColors = when (bestRarity) {
    CardRarity.MYTHIC, CardRarity.LEGENDARY -> ChromeLight
    CardRarity.COMMON, CardRarity.RARE, CardRarity.EPIC -> {
        val palette = bestRarity.toPalette()
        PackLightColors(core = palette.accent, glow = palette.background, rayA = palette.accent, rayB = palette.background)
    }
}

/** Irisation du projecteur pour [bestRarity] : identique pour les deux raretés cachées, comme leur couleur. */
internal fun packIridescence(bestRarity: CardRarity): Float = when (bestRarity) {
    CardRarity.MYTHIC, CardRarity.LEGENDARY -> CHROME_IRIDESCENCE
    CardRarity.COMMON, CardRarity.RARE, CardRarity.EPIC -> NO_IRIDESCENCE
}

/**
 * Uniformes du shader du projecteur, dans l'ordre `core.rgb, glow.rgb, rayA.rgb, rayB.rgb, iridescence`
 * ([SPOTLIGHT_UNIFORM_COUNT] flottants). Fonction pure : les tests vérifient que les raretés cachées donnent
 * exactement les mêmes valeurs.
 */
internal fun spotlightUniforms(colors: PackLightColors, iridescence: Float): FloatArray = floatArrayOf(
    colors.core.red, colors.core.green, colors.core.blue,
    colors.glow.red, colors.glow.green, colors.glow.blue,
    colors.rayA.red, colors.rayA.green, colors.rayA.blue,
    colors.rayB.red, colors.rayB.green, colors.rayB.blue,
    iridescence,
)

/** Uniformes du projecteur pour la meilleure carte du pack. */
internal fun spotlightUniforms(bestRarity: CardRarity): FloatArray =
    spotlightUniforms(packLightColors(bestRarity), packIridescence(bestRarity))
