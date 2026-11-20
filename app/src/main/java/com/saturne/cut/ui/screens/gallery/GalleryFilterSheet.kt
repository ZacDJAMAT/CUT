package com.saturne.cut.ui.screens.gallery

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

private val Gold = Color(0xFFBF9A4A)
private val SectionTitle = Color.White.copy(alpha = 0.6f)

/** Contenu de la feuille « Filtres » : mode d'affichage, type de carte, rareté et options. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GalleryFilterSheetContent(
    filters: GalleryFilterState,
    onShowAllCardsChange: (Boolean) -> Unit,
    onToggleKind: (CardKind) -> Unit,
    onToggleRarity: (CardRarity) -> Unit,
    onToggleNotorietyScore: () -> Unit,
    onClear: () -> Unit,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Filtres", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            TextButton(
                onClick = onClear,
                enabled = filters.selectedKinds.isNotEmpty() || filters.selectedRarities.isNotEmpty()
            ) { Text("Réinitialiser", color = Color(0xFFF0B8B0).copy(alpha = if (filters.selectedKinds.isNotEmpty() || filters.selectedRarities.isNotEmpty()) 1f else 0.35f)) }
        }

        SectionLabel("Afficher")
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            val colors = SegmentedButtonDefaults.colors(
                activeContainerColor = Gold.copy(alpha = 0.25f),
                activeContentColor = Gold,
                activeBorderColor = Gold,
                inactiveContentColor = Color.White,
                inactiveBorderColor = Color.White.copy(alpha = 0.25f)
            )
            SegmentedButton(
                selected = !filters.showAllCards,
                onClick = { onShowAllCardsChange(false) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = colors
            ) { Text("Mes cartes") }
            SegmentedButton(
                selected = filters.showAllCards,
                onClick = { onShowAllCardsChange(true) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = colors
            ) { Text("Toutes les cartes") }
        }

        SectionLabel("Type de carte")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CardKind.entries.forEach { kind ->
                val selected = kind in filters.selectedKinds
                FilterChip(
                    selected = selected,
                    onClick = { onToggleKind(kind) },
                    label = { Text(kind.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = Color.White,
                        selectedContainerColor = Gold,
                        selectedLabelColor = Color.Black
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = Color.White.copy(alpha = 0.25f),
                        selectedBorderColor = Gold
                    )
                )
            }
        }

        SectionLabel("Rareté")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CardRarity.entries.forEach { rarity ->
                val selected = rarity in filters.selectedRarities
                val palette = rarity.toPalette()
                FilterChip(
                    selected = selected,
                    onClick = { onToggleRarity(rarity) },
                    label = { Text(rarity.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = Color.Transparent,
                        labelColor = palette.accent,
                        selectedContainerColor = palette.background,
                        selectedLabelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = palette.background.copy(alpha = 0.7f),
                        selectedBorderColor = palette.accent
                    )
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Afficher le score de notoriété", color = Color.White, fontSize = 15.sp)
            Switch(
                checked = filters.showNotorietyScore,
                onCheckedChange = { onToggleNotorietyScore() },
                colors = SwitchDefaults.colors(checkedThumbColor = Gold, checkedTrackColor = Gold.copy(alpha = 0.4f))
            )
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black),
            modifier = Modifier.fillMaxWidth()
        ) { Text("Terminé", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Spacer(Modifier.height(18.dp))
    Text(text.uppercase(), color = SectionTitle, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Spacer(Modifier.height(8.dp))
}
