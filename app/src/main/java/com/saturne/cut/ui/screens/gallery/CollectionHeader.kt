package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

private val Gold = Color(0xFFBF9A4A)
private val FieldBackground = Color(0xFF1A1724)
private val FieldShape = RoundedCornerShape(12.dp)

/**
 * En-tête de la collection : ligne « Collection » (détails de progression au clic), recherche,
 * bascule « Mes cartes / Toutes les cartes » avec bouton de tri, puis filtres par type et par rareté.
 */
@Composable
fun CollectionHeader(
    progress: CollectionProgress?,
    filters: GalleryFilterState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onShowAllCardsChange: (Boolean) -> Unit,
    onToggleKind: (CardKind) -> Unit,
    onToggleRarity: (CardRarity) -> Unit,
    onClearFilters: () -> Unit,
    onOpenSort: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        CollectionTitleRow(progress)

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Rechercher par titre...", color = Color.White.copy(0.5f), fontSize = 14.sp) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Gold) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Effacer", tint = Color.White.copy(0.7f))
                    }
                }
            },
            singleLine = true,
            shape = FieldShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedContainerColor = FieldBackground, unfocusedContainerColor = FieldBackground,
                focusedBorderColor = Gold, unfocusedBorderColor = Color.White.copy(0.15f)
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ModeToggle(
                showAllCards = filters.showAllCards,
                onShowAllCardsChange = onShowAllCardsChange,
                modifier = Modifier.weight(1f)
            )
            SortButton(onClick = onOpenSort)
        }

        // Types de cartes, puis raretés (de la plus rare à la plus commune) : une pastille par valeur
        InitialChips(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            CardKind.entries.forEach { kind ->
                InitialChip(
                    letter = kind.label.first().toString(),
                    description = kind.label,
                    selected = kind in filters.selectedKinds,
                    accent = Gold,
                    onClick = { onToggleKind(kind) }
                )
            }
        }
        InitialChips(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            CardRarity.entries.reversed().forEach { rarity ->
                InitialChip(
                    letter = rarity.label.first().toString(),
                    description = rarity.label,
                    selected = rarity in filters.selectedRarities,
                    accent = rarity.toPalette().accent,
                    selectedBackground = rarity.toPalette().background,
                    onClick = { onToggleRarity(rarity) }
                )
            }
        }

        if (filters.selectedKinds.isNotEmpty() || filters.selectedRarities.isNotEmpty()) {
            TextButton(onClick = onClearFilters, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Réinitialiser les filtres", color = Color.White.copy(0.6f), fontSize = 13.sp)
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Ligne « Collection » tout en haut : un tap déroule le détail des cartes possédées (total, rareté, type). */
@Composable
private fun CollectionTitleRow(progress: CollectionProgress?) {
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            modifier = Modifier
                .clip(FieldShape)
                .clickable { expanded = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Collection", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            progress?.overall?.let {
                Spacer(Modifier.width(12.dp))
                Text("${it.owned} / ${it.total}", color = Gold, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            }
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = "Détails de la collection",
                tint = Color.White.copy(0.7f)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = FieldBackground) {
            CollectionProgressMenuContent(progress)
        }
    }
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
        inactiveBorderColor = Color.White.copy(alpha = 0.15f)
    )
    SingleChoiceSegmentedButtonRow(modifier) {
        SegmentedButton(
            selected = !showAllCards,
            onClick = { onShowAllCardsChange(false) },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            colors = colors,
            icon = {}
        ) { Text("Mes cartes", fontSize = 13.sp, maxLines = 1) }
        SegmentedButton(
            selected = showAllCards,
            onClick = { onShowAllCardsChange(true) },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            colors = colors,
            icon = {}
        ) { Text("Toutes les cartes", fontSize = 13.sp, maxLines = 1) }
    }
}

/** Bouton tout à droite : ouvre le menu de tri. */
@Composable
private fun SortButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(FieldShape)
            .background(FieldBackground)
            .border(BorderStroke(1.dp, Color.White.copy(0.15f)), FieldShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Trier", tint = Color.White)
    }
}

@Composable
private fun InitialChips(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { content() }
}

/** Pastille ronde avec l'initiale d'une valeur de filtre ; entourée quand elle est sélectionnée. */
@Composable
private fun InitialChip(
    letter: String,
    description: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    selectedBackground: Color = accent,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(if (selected) selectedBackground.copy(alpha = 0.35f) else Color.Transparent)
            .border(BorderStroke(1.5.dp, if (selected) accent else Color.White.copy(0.12f)), CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = letter,
            color = if (selected) accent else accent.copy(alpha = 0.75f),
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
