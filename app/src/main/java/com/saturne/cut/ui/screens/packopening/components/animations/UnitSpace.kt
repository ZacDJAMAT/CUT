package com.saturne.cut.ui.screens.packopening.components.animations

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate

/*
 * Dessin en « espace unité » : un dégradé construit une seule fois (constante ou cache) en coordonnées locales,
 * de 0 à 1 ou centré sur l'origine de rayon 1, est placé à chaque image par translation et mise à l'échelle au lieu
 * d'être recréé à sa position. Le pinceau garde ainsi son shader d'une image à l'autre.
 */

/**
 * Repère où l'abscisse 0..1 couvre [startX]..[endX] à l'ordonnée [y] (l'axe vertical reste en pixels). Pour des traits
 * horizontaux de (0, 0) à (1, 0) : leur épaisseur n'est pas déformée, mais une extrémité arrondie le serait.
 */
internal inline fun DrawScope.alongSpan(startX: Float, endX: Float, y: Float, block: DrawScope.() -> Unit) {
    translate(startX, y) { scale(endX - startX, 1f, pivot = Offset.Zero, block = block) }
}

/** Repère centré sur [center] où le cercle unité devient une ellipse de demi-axes [radiusX] et [radiusY]. */
internal inline fun DrawScope.inEllipse(center: Offset, radiusX: Float, radiusY: Float, block: DrawScope.() -> Unit) {
    translate(center.x, center.y) { scale(radiusX, radiusY, pivot = Offset.Zero, block = block) }
}
