package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints

/**
 * Occupe la place du parent, débordant de [top] pixels au-dessus et [bottom] au-dessous : pour les fonds plein écran
 * dessinés jusque sous les barres système depuis un parent qui s'arrête à leur bord.
 */
internal fun Modifier.bleedVertically(top: Int, bottom: Int): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, constraints.maxHeight + top + bottom))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, -top) }
}
