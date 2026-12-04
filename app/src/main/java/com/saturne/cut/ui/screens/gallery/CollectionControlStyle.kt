package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.sheet.SheetColors

/*
 * Style commun des commandes de la collection (recherche, bascule « Ma collection / Global », bouton « Trier », types,
 * lignes de la feuille « Trier ») : celui des lignes de tri, au style de la fiche d'une carte. Au repos, fond transparent
 * et liseré argenté fin ; choisi ou actif, fond doré léger et liseré doré plus épais, le libellé passant en gras.
 */

/** Forme des commandes, celle des lignes de tri. */
internal val ControlShape = RoundedCornerShape(14.dp)

/** Liseré d'une commande : fin au repos, plus épais et doré quand elle est choisie. */
internal val CONTROL_BORDER = 1.dp
internal val CONTROL_SELECTED_BORDER = 1.5.dp

/** Fond doré léger d'une commande choisie : le libellé clair y reste lisible. */
internal const val CONTROL_SELECTED_ALPHA = 0.12f

/** Fond d'une commande choisie. */
internal val ControlSelectedBackground = SheetColors.Accent.copy(alpha = CONTROL_SELECTED_ALPHA)

/** Liseré d'une commande selon son état. */
internal fun controlBorder(selected: Boolean): BorderStroke =
    if (selected) BorderStroke(CONTROL_SELECTED_BORDER, SheetColors.Accent) else BorderStroke(CONTROL_BORDER, SheetColors.Outline)

/** Forme, fond et liseré d'une commande, à placer avant son `clickable` pour que l'onde suive la forme. */
internal fun Modifier.controlSurface(selected: Boolean, shape: Shape = ControlShape): Modifier =
    clip(shape)
        .background(if (selected) ControlSelectedBackground else Color.Transparent)
        .border(controlBorder(selected), shape)
