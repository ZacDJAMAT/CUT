package com.saturne.cut.ui.components.battle.card

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/* Dimensions internes d'une carte de combat, par taille d'affichage. */
internal val ScrimBrush = Brush.verticalGradient(
    listOf(
        Color.Transparent,
        Color.Black.copy(alpha = 0.5f),
        Color.Black.copy(alpha = 0.88f),
    )
)

/** Dimensions internes par taille de carte adaptées au style Marvel Snap. */
internal class CardMetrics(
    val corner: Dp,
    val border: Dp,
    val costBadge: Dp,
    val atkBadge: Dp,
    val pvBadge: Dp,
    val popoutOffset: Dp,
    val titleSp: Float,
    val smallSp: Float,
    val stampSp: Float,
    val inset: Dp,
    /** Autocollants de bonus : taille de chacun et hauteur au-dessus du bas de la carte (au-dessus du bandeau de titre). */
    val stickerSize: Dp,
    val stickerBottom: Dp,
)

internal fun metricsFor(size: CardSize) = when (size) {
    CardSize.HAND -> CardMetrics(
        corner = 8.dp, border = 2.dp, costBadge = 24.dp, atkBadge = 24.dp, pvBadge = 24.dp,
        popoutOffset = 4.dp, titleSp = 9.5f, smallSp = 8f, stampSp = 17f, inset = 3.dp,
        stickerSize = 30.dp, stickerBottom = 31.dp,
    )
    CardSize.BOARD -> CardMetrics(
        corner = 5.dp, border = 1.5.dp, costBadge = 16.dp, atkBadge = 16.dp, pvBadge = 16.dp,
        popoutOffset = 2.5.dp, titleSp = 7f, smallSp = 6f, stampSp = 11f, inset = 2.dp,
        stickerSize = 22.dp, stickerBottom = 20.dp,
    )
    CardSize.DETAIL -> CardMetrics(
        corner = 12.dp, border = 3.dp, costBadge = 38.dp, atkBadge = 38.dp, pvBadge = 38.dp,
        popoutOffset = 6.dp, titleSp = 15f, smallSp = 11f, stampSp = 30f, inset = 6.dp,
        stickerSize = 46.dp, stickerBottom = 46.dp,
    )
}
