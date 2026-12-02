package com.saturne.cut.ui.components

import androidx.compose.ui.unit.dp

/** Valeurs communes des grilles de cartes (collection, vitrine…). */
object CardGridDefaults {
    /**
     * Largeur minimale d'une cellule pour `GridCells.Adaptive` : deux colonnes sur un téléphone de 360 dp,
     * davantage sur tablette. Valeur à confirmer sur appareil au lot 4.
     */
    val MinCellWidth = 140.dp
}
