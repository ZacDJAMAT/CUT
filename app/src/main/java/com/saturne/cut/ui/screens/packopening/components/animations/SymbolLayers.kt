package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.graphics.Color

/**
 * Lecture seule des couches du fond à symboles, pour le dessin ([SymbolBackdrop]) : leur ordre, leur couleur et leur
 * opacité, sans rien de leur pilotage. Les valeurs sont des états lus au dessin : un fondu ne recompose pas.
 */
internal interface SymbolLayers {
    /** Couleurs possibles des couches (couleur principale de la rareté), fixes ; [layerColorIndex] y renvoie. */
    val colors: List<Color>

    /** Nombre de couches, la position 0 étant celle du dessous. */
    val layerCount: Int

    /** Indice dans [colors] de la couleur de la couche à [position]. */
    fun layerColorIndex(position: Int): Int

    /** Opacité (0..1) de la couche à [position]. */
    fun layerAlpha(position: Int): Float

    /** Part de l'écran couverte par l'ensemble des couches (0..1) ; 0 : rien à dessiner. */
    val coverage: Float

    /** Position de la première couche à dessiner : une couche opaque cache tout ce qui est dessous. */
    fun lowestVisibleLayer(): Int
}
