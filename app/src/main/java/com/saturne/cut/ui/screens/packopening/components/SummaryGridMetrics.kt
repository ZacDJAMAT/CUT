package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.CardGridDefaults

/** Marge des cartes et du bouton aux bords de l'écran. */
internal val SUMMARY_HORIZONTAL_PADDING_DP = 16.dp

/** Marge au-dessus de la première rangée de cartes. */
internal val SUMMARY_GRID_TOP_PADDING_DP = 4.dp

/** Marge sous la dernière rangée de cartes, en fin de défilement, avant le bouton fixé en bas. */
internal val SUMMARY_GRID_BOTTOM_PADDING_DP = 8.dp

/** Espace entre deux colonnes de cartes du bilan. */
internal val SUMMARY_GRID_HORIZONTAL_SPACING_DP = 12.dp

/** Espace entre deux rangées de cartes du bilan. */
internal val SUMMARY_GRID_VERTICAL_SPACING_DP = 14.dp

/**
 * Hauteur minimale de grille sous laquelle un bouton fixé en bas ne laisserait plus voir une carte entière : la hauteur
 * d'une carte à la largeur réelle de cellule, marges haute et basse de la grille comprises.
 *
 * La cellule est recalculée comme le fait `GridCells.Adaptive` : autant de colonnes que la largeur minimale le permet,
 * puis la place restante répartie entre elles. Partir de la seule largeur minimale sous-estimerait la hauteur d'une
 * carte dans une fenêtre large mais basse (écran partagé), où le bouton resterait fixe sans carte visible en entier.
 *
 * @param availableWidth largeur mesurée du bilan, encoche latérale déjà déduite.
 */
internal fun summaryMinGridHeight(availableWidth: Dp): Dp {
    val innerWidth = (availableWidth - SUMMARY_HORIZONTAL_PADDING_DP * 2).coerceAtLeast(0.dp)
    val spacing = SUMMARY_GRID_HORIZONTAL_SPACING_DP
    val columns = ((innerWidth + spacing) / (CardGridDefaults.MinCellWidth + spacing)).toInt().coerceAtLeast(1)
    val cellWidth = (innerWidth - spacing * (columns - 1)) / columns
    return cellWidth / CardDimensions.ASPECT_RATIO + SUMMARY_GRID_TOP_PADDING_DP + SUMMARY_GRID_BOTTOM_PADDING_DP
}
