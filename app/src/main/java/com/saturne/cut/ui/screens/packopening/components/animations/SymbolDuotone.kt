package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter

/** Luminosité du fond d'une couche, en fraction de la couleur de la rareté : sombre, mais nettement teinté. */
internal const val GROUND_BRIGHTNESS = 0.2f

/** Luminosité des contours des symboles, en fraction de la couleur de la rareté : lisibles sans concurrencer la carte. */
internal const val STROKE_BRIGHTNESS = 0.95f

/**
 * Bichromie d'une rareté : un fond uni [ground] et la couleur [stroke] des traits. La tuile de symboles ne porte que
 * l'opacité des traits : [strokes] la colore (le noir de la tuile prend la couleur, son opacité est gardée), et les
 * traits s'ajoutent au fond en mode additif. Construite une fois par rareté.
 */
internal class SymbolDuotone(val ground: Color, val stroke: Color) {
    val strokes: ColorFilter = ColorFilter.tint(stroke)
}

/**
 * Bichromie tirée de la couleur principale [rarityColor] de la rareté (`RarityPalette.background`). Les deux tons en
 * dérivent plutôt que de l'accent : l'accent est presque blanc pour toutes les raretés et, assombri, ne distinguerait
 * plus le gris, le bleu et le violet.
 */
internal fun symbolDuotone(rarityColor: Color): SymbolDuotone = SymbolDuotone(
    ground = scaled(rarityColor, GROUND_BRIGHTNESS),
    stroke = scaled(rarityColor, STROKE_BRIGHTNESS),
)

private fun scaled(color: Color, factor: Float) =
    Color(red = color.red * factor, green = color.green * factor, blue = color.blue * factor)
