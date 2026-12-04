package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft

/** Or de l'en-tête, le même que le compteur de la barre du haut. */
private val Gold = SheetColors.Accent
/** Fond du menu de progression, déroulé sous la barre du haut. */
internal val FieldBackground = Color(0xFF1A1724)

/** Opacité de l'indication de la recherche, argentée comme les étiquettes de la fiche. */
private const val HINT_ALPHA = 0.7f

/** Fond de la sélection de texte dans la recherche. */
private const val SELECTION_ALPHA = 0.4f

private val HEADER_HORIZONTAL_PADDING = 16.dp
private val SEARCH_VERTICAL_PADDING = 4.dp

/** Espace au-dessus et au-dessous de la rangée « bascule | Trier ». */
private val ROW_SPACING = 12.dp

/** Espace entre la bascule et le bouton « Trier ». */
private val TOGGLE_SORT_SPACING = 8.dp

/** Espace horizontal entre les puces de filtre, et vertical entre deux lignes en grande police. */
private val CHIP_SPACING = 8.dp
private val CHIP_ROW_SPACING = 4.dp

/** Espace au-dessus des types, puis entre types et raretés. */
private val FILTER_ROWS_TOP_PADDING = 8.dp
private val FILTER_ROWS_GAP = 12.dp

/** Marge sous les raretés, réduite : la grille ajoute déjà sa propre marge haute. */
private val BOTTOM_SPACING = 4.dp
private val HINT_SIZE = 15.sp
private val MODE_LABEL_SIZE = 13.sp

/**
 * Partie repliable de l'en-tête de la collection : recherche, bascule « Ma collection / Global » avec le bouton « Trier »,
 * puis les types et les raretés, appliqués dès le tap. Le titre et la progression sont dans la barre du haut.
 * @param onSearchFocused la recherche prend le focus : l'en-tête doit être entièrement visible
 */
@Composable
fun CollectionHeader(
    filters: GalleryFilterState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocused: () -> Unit,
    onShowAllCardsChange: (Boolean) -> Unit,
    onOpenSort: () -> Unit,
    onToggleKind: (CardKind) -> Unit,
    onToggleRarity: (CardRarity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        SearchField(searchQuery, onSearchQueryChange, onSearchFocused)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = HEADER_HORIZONTAL_PADDING, vertical = ROW_SPACING),
            horizontalArrangement = Arrangement.spacedBy(TOGGLE_SORT_SPACING),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeToggle(
                showAllCards = filters.showAllCards,
                onShowAllCardsChange = onShowAllCardsChange,
                modifier = Modifier.weight(1f)
            )
            SortButton(filters, onClick = onOpenSort)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = HEADER_HORIZONTAL_PADDING)
                .padding(top = FILTER_ROWS_TOP_PADDING),
            horizontalArrangement = Arrangement.spacedBy(CHIP_SPACING),
        ) {
            CardKind.entries.forEach { kind ->
                TypePill(kind.label, selected = kind in filters.selectedKinds, onToggle = { onToggleKind(kind) })
            }
        }
        FilterChipsRow(Modifier.padding(top = FILTER_ROWS_GAP)) {
            CardRarity.entries.forEach { rarity ->
                RarityChip(rarity, selected = rarity in filters.selectedRarities, onToggle = { onToggleRarity(rarity) })
            }
        }
        Spacer(Modifier.height(BOTTOM_SPACING))
    }
}

/**
 * Recherche au style des lignes de tri : liseré argenté au repos, doré au focus ; une recherche en cours reste dorée
 * comme un filtre actif, loupe comprise.
 */
@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, onFocused: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val active = query.isNotEmpty()
    val activeBackground = if (active) ControlSelectedBackground else Color.Transparent
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.collection_search_hint), color = SheetSoft.copy(HINT_ALPHA), fontSize = HINT_SIZE) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = if (focused || active) Gold else SheetSoft) },
        trailingIcon = {
            if (active) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.collection_search_clear), tint = SheetSoft)
                }
            }
        },
        singleLine = true,
        shape = ControlShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = SheetColors.OnDark, unfocusedTextColor = SheetColors.OnDark,
            focusedContainerColor = activeBackground, unfocusedContainerColor = activeBackground,
            focusedBorderColor = Gold, unfocusedBorderColor = if (active) Gold else SheetColors.Outline,
            cursorColor = SheetColors.Gold,
            selectionColors = TextSelectionColors(handleColor = SheetColors.Gold, backgroundColor = SheetColors.Gold.copy(SELECTION_ALPHA)),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = HEADER_HORIZONTAL_PADDING, vertical = SEARCH_VERTICAL_PADDING)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
    )
}

/** Bascule « Mes cartes / Toutes les cartes ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeToggle(showAllCards: Boolean, onShowAllCardsChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = SegmentedButtonDefaults.colors(
        activeContainerColor = Gold.copy(alpha = 0.25f),
        activeContentColor = Gold,
        activeBorderColor = Gold,
        inactiveContainerColor = FieldBackground,
        inactiveContentColor = Color.White,
        inactiveBorderColor = Color.White.copy(alpha = 0.15f),
    )
    SingleChoiceSegmentedButtonRow(modifier) {
        SegmentedButton(
            selected = !showAllCards,
            onClick = { onShowAllCardsChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            colors = colors,
            icon = {},
        ) { Text(stringResource(R.string.collection_mode_mine), fontSize = MODE_LABEL_SIZE, maxLines = 1) }
        SegmentedButton(
            selected = showAllCards,
            onClick = { onShowAllCardsChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            colors = colors,
            icon = {},
        ) { Text(stringResource(R.string.collection_mode_all), fontSize = MODE_LABEL_SIZE, maxLines = 1) }
    }
}

/**
 * Rangée de puces sans défilement, rapprochées vers la gauche dans les marges de l'en-tête ; en grande police,
 * les puces passent à la ligne plutôt que d'être coupées.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterChipsRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier
            .fillMaxWidth()
            .padding(horizontal = HEADER_HORIZONTAL_PADDING),
        horizontalArrangement = Arrangement.spacedBy(CHIP_SPACING),
        verticalArrangement = Arrangement.spacedBy(CHIP_ROW_SPACING),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) { content() }
}
