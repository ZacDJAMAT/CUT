package com.saturne.cut.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.saturne.cut.R

/**
 * Rend une carte cliquable et fournit ses bornes (coordonnées fenêtre) au clic,
 * pour que [CardZoomOverlay] puisse animer l'agrandissement depuis cette position.
 * Les lecteurs d'écran annoncent un bouton et son action, « Agrandir la carte ».
 */
fun Modifier.clickableWithBounds(onClick: (Rect) -> Unit): Modifier = composed {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val openLabel = stringResource(R.string.card_zoom_open)
    this
        // Place entière, même quand la liste en rogne une partie : l'agrandissement part de la vraie taille de la carte
        .onGloballyPositioned { bounds = Rect(it.positionInWindow(), Size(it.size.width.toFloat(), it.size.height.toFloat())) }
        .clickable(onClickLabel = openLabel, role = Role.Button) { onClick(bounds) }
}
