package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.BoosterPackTemplate
import com.saturne.cut.ui.components.BoosterStyle

/** Taille d'origine du sachet ([BoosterPackTemplate] se dessine toujours à cette taille). */
internal val PACK_NATIVE_WIDTH_DP = 270.dp
internal val PACK_NATIVE_HEIGHT_DP = 465.dp

/**
 * Sachet de la boutique, réduit à [width] (hauteur proportionnelle). Le gabarit garde sa taille d'origine et est mis à
 * l'échelle au dessin : textes et cadre restent proportionnés. Annoncé par TalkBack sous le nom [description] seulement.
 */
@Composable
internal fun ShopPackImage(style: BoosterStyle, width: Dp, description: String, modifier: Modifier = Modifier) {
    val scale = width / PACK_NATIVE_WIDTH_DP
    Box(
        modifier
            .size(width, PACK_NATIVE_HEIGHT_DP * scale)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        BoosterPackTemplate(
            style = style,
            modifier = Modifier
                .requiredSize(PACK_NATIVE_WIDTH_DP, PACK_NATIVE_HEIGHT_DP)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        )
    }
}
