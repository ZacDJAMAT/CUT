package com.saturne.cut.ui.components

import androidx.compose.ui.unit.dp

/** Valeurs communes des grilles de cartes (collection, vitrine…). */
object CardGridDefaults {
    /**
     * Largeur minimale d'une cellule pour `GridCells.Adaptive` : deux colonnes sur un téléphone de 360 dp,
     * davantage sur tablette.
     */
    val MinCellWidth = 140.dp

    /** Espace entre deux colonnes de cartes. */
    val HorizontalSpacing = 12.dp

    /** Espace entre deux rangées de cartes. */
    val VerticalSpacing = 14.dp

    /** Marge autour de la grille. */
    val ContentPadding = 16.dp
}
