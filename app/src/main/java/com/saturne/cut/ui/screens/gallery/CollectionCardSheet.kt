package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.theme.toPalette
import java.text.DateFormat
import java.util.Date

/** Fiche d'une carte de la collection : la carte en grand, sa rareté, son nombre d'exemplaires et sa date d'obtention. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectionCardSheet(galleryCard: GalleryCard, onDismiss: () -> Unit) {
    val card = galleryCard.card
    val palette = card.rarity.toPalette()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF1A1724)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CutCard(card = card, modifier = Modifier.width(220.dp))
            Spacer(Modifier.height(16.dp))

            Text(card.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${card.kind.label} · ${card.rarity.label}",
                color = palette.accent,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(16.dp))

            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(
                    label = "Exemplaires",
                    value = if (galleryCard.owned) "×${galleryCard.count}" else "Non obtenue"
                )
                galleryCard.acquiredAt?.let { InfoRow("Obtenue le", formatDate(it)) }
                card.subtitle?.takeIf { it.isNotBlank() }?.let { InfoRow(if (card.kind.isPerson) "Connu pour" else "Année", it) }
                card.director?.takeIf { it.isNotBlank() }?.let { InfoRow("Réalisation", it) }
                card.saga?.takeIf { it.isNotBlank() }?.let { InfoRow("Saga", it) }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(label, color = Color.White.copy(0.6f), fontSize = 14.sp)
        Spacer(Modifier.width(16.dp))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private fun formatDate(epochMillis: Long): String =
    DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMillis))
