package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetColors

/** Côté du bouton « Trier » : la cible tactile standard, aussi la hauteur de la bascule voisine pour les aligner. */
internal val SORT_BUTTON_SIZE = 48.dp

/** Point doré d'un tri personnalisé, et son retrait depuis le coin du bouton. */
private val BADGE_DOT_SIZE = 8.dp
private val BADGE_INSET = 6.dp

/**
 * Bouton « Trier », en icône seule pour laisser la place à la bascule ; un tri autre que celui par défaut le dore
 * comme une ligne de tri choisie et y ajoute un point doré, et le tri en vigueur est annoncé aux lecteurs d'écran.
 */
@Composable
internal fun SortButton(filters: GalleryFilterState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.collection_sort)
    val current = stringResource(filters.effectiveSort().labelRes())
    val customized = !filters.isSortDefault()
    val tint = if (customized) SheetColors.Accent else SheetColors.OnDark
    Box(
        modifier = modifier
            .size(SORT_BUTTON_SIZE)
            // Un tri personnalisé est marqué comme une ligne de tri choisie
            .controlSurface(customized)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = current
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, tint = tint)
        if (customized) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = BADGE_INSET, end = BADGE_INSET)
                    .size(BADGE_DOT_SIZE)
                    .clip(CircleShape)
                    .background(SheetColors.Accent)
            )
        }
    }
}
