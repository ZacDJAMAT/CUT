package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

private val Gold = Color(0xFFBF9A4A)
private val FieldBackground = Color(0xFF1A1724)
private val FieldShape = RoundedCornerShape(12.dp)

/**
 * En-tête de la collection : titre, progression, recherche, mode d'affichage (menu déroulant),
 * tri, filtres et raccourci par rareté.
 */
@Composable
fun CollectionHeader(
    progress: CollectionProgress?,
    filters: GalleryFilterState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onShowAllCardsChange: (Boolean) -> Unit,
    onToggleRarity: (CardRarity) -> Unit,
    onClearRarities: () -> Unit,
    onOpenSort: () -> Unit,
    onOpenFilters: () -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        Text(
            "Collection",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        CollectionProgressHeader(progress = progress, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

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
            ModeDropdown(
                showAllCards = filters.showAllCards,
                onShowAllCardsChange = onShowAllCardsChange,
                modifier = Modifier.weight(1.4f)
            )
            DropdownField(label = "Trier", onClick = onOpenSort, modifier = Modifier.weight(1f))
            FiltersButton(active = filters.selectedKinds.isNotEmpty(), onClick = onOpenFilters)
        }

        RarityChips(
            selected = filters.selectedRarities,
            onToggle = onToggleRarity,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        if (filters.selectedRarities.isNotEmpty()) {
            TextButton(onClick = onClearRarities, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White.copy(0.6f), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Réinitialiser rareté", color = Color.White.copy(0.6f), fontSize = 13.sp)
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** Champ à l'aspect d'un menu déroulant ; [onClick] ouvre ce qu'il contrôle. */
@Composable
private fun DropdownField(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(FieldShape)
            .background(FieldBackground)
            .border(BorderStroke(1.dp, Color.White.copy(0.15f)), FieldShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, tint = Color.White.copy(0.7f))
    }
}

/** Menu déroulant du mode : « Mes cartes » ou « Toutes les cartes ». */
@Composable
private fun ModeDropdown(showAllCards: Boolean, onShowAllCardsChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        DropdownField(
            label = if (showAllCards) "Toutes les cartes" else "Mes cartes",
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = FieldBackground) {
            listOf(false to "Mes cartes", true to "Toutes les cartes").forEach { (all, label) ->
                DropdownMenuItem(
                    text = { Text(label, color = if (all == showAllCards) Gold else Color.White) },
                    onClick = {
                        expanded = false
                        onShowAllCardsChange(all)
                    }
                )
            }
        }
    }
}

@Composable
private fun FiltersButton(active: Boolean, onClick: () -> Unit) {
    val tint = if (active) Gold else Color.White
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(FieldShape)
            .background(if (active) Gold.copy(alpha = 0.2f) else FieldBackground)
            .border(BorderStroke(1.dp, if (active) Gold else Color.White.copy(0.15f)), FieldShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Default.FilterList, contentDescription = "Filtres", tint = tint)
    }
}

/** Une pastille par rareté, à la couleur de la rareté ; entourée quand elle est sélectionnée. */
@Composable
private fun RarityChips(selected: Set<CardRarity>, onToggle: (CardRarity) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CardRarity.entries.forEach { rarity ->
            val palette = rarity.toPalette()
            val isSelected = rarity in selected
            val shape = RoundedCornerShape(50)
            Text(
                text = rarity.label,
                color = if (isSelected) palette.accent else palette.accent.copy(alpha = 0.7f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(shape)
                    .background(if (isSelected) palette.background.copy(alpha = 0.35f) else Color.Transparent)
                    .border(BorderStroke(1.5.dp, if (isSelected) palette.accent else Color.Transparent), shape)
                    .clickable { onToggle(rarity) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }
}
