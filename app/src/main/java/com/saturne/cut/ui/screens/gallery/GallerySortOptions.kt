package com.saturne.cut.ui.screens.gallery

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft

/** Hauteur minimale d'une ligne de tri : au-dessus de la cible tactile d'accessibilité (48 dp). */
private val SORT_ROW_MIN_HEIGHT = 52.dp

/** Espace entre deux lignes de tri. */
private val SORT_ROW_GAP = 8.dp

private val SORT_ROW_HORIZONTAL_PADDING = 16.dp

/** Espace entre l'indicateur et son libellé. */
private val SORT_ROW_SPACING = 14.dp

/** Indicateur : anneau doré, avec un point plein quand la ligne est choisie. */
private val INDICATOR_SIZE = 22.dp
private val INDICATOR_RING = 2.dp
private val INDICATOR_DOT_SIZE = 10.dp

private val SORT_LABEL_SIZE = 16.sp

/** Libellé court d'un tri. */
@StringRes
internal fun SortOption.labelRes(): Int = when (this) {
    SortOption.NOTORIETY_SCORE_DESC -> R.string.sort_notoriety_desc
    SortOption.NOTORIETY_SCORE_ASC -> R.string.sort_notoriety_asc
    SortOption.RARITY_DESC -> R.string.sort_rarity_desc
    SortOption.RARITY_ASC -> R.string.sort_rarity_asc
    SortOption.ALPHABETICAL -> R.string.sort_alphabetical
    SortOption.RELEASE_YEAR -> R.string.sort_release_year
    SortOption.ACQUIRED_RECENT -> R.string.sort_acquired_recent
    SortOption.ACQUIRED_OLDEST -> R.string.sort_acquired_oldest
}

/** Tris proposés : ceux par date d'obtention n'existent que pour les cartes possédées. */
internal fun availableSorts(showAllCards: Boolean): List<SortOption> =
    SortOption.entries.filter { !it.needsCollection || !showAllCards }

/**
 * Liste de tris à choix unique, annoncée comme un groupe de boutons radio : chaque tri est une ligne arrondie,
 * tout entière cible tactile ; la ligne choisie est liserée d'or, teintée et son libellé passe en gras.
 * [selected] est le tri effectivement appliqué, pour que la ligne cochée dise vrai.
 */
@Composable
internal fun SortOptionList(
    options: List<SortOption>,
    selected: SortOption,
    onSelect: (SortOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(SORT_ROW_GAP)) {
        options.forEach { option ->
            val isSelected = option == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = SORT_ROW_MIN_HEIGHT)
                    .controlSurface(isSelected)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(horizontal = SORT_ROW_HORIZONTAL_PADDING),
                horizontalArrangement = Arrangement.spacedBy(SORT_ROW_SPACING),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SortIndicator(isSelected)
                Text(
                    stringResource(option.labelRes()),
                    color = SheetColors.OnDark,
                    fontSize = SORT_LABEL_SIZE,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

/** Bouton radio dessiné au style de la feuille ; purement visuel, l'état est porté par la ligne. */
@Composable
private fun SortIndicator(selected: Boolean) {
    Box(
        Modifier
            .size(INDICATOR_SIZE)
            .border(BorderStroke(INDICATOR_RING, if (selected) SheetColors.Accent else SheetSoft), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(INDICATOR_DOT_SIZE).clip(CircleShape).background(SheetColors.Accent))
    }
}
