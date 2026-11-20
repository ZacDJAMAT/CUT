package com.saturne.cut.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.theme.RarityPalette

// Talon détachable du ticket de la carte CUT : encoches et métadonnées.

@Composable
internal fun TicketStubSection(
    card: CutCardModel,
    palette: RarityPalette,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // Dessin de la ligne pointillée et des deux encoches demi-cercles (Ticket de cinéma)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(0f, 0f),
                end = Offset(size.width, 0f),
                strokeWidth = 1.dp.toPx(),
                pathEffect = dashEffect
            )

            // Encoches latérales du ticket
            val notchRadius = 5.5.dp.toPx()
            drawCircle(
                color = palette.background,
                radius = notchRadius,
                center = Offset(x = -6.dp.toPx(), y = 0f)
            )
            drawCircle(
                color = palette.background,
                radius = notchRadius,
                center = Offset(x = size.width + 6.dp.toPx(), y = 0f)
            )
        }

        // Métadonnées centrées dans le talon (masquées pour les cartes légendaires)
        if (card.rarity != CardRarity.LEGENDARY) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 6.dp, start = 12.dp, end = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                if (legendary != null) {
                    LegendaryStubLines(state = legendary, accentColor = palette.accent)
                } else {
                    MetadataDetails(card = card, accentColor = palette.accent)
                }
            }
        }
    }
}

@Composable
private fun MetadataDetails(
    card: CutCardModel,
    accentColor: Color
) {
    if (card.kind.isPerson) {
        if (!card.subtitle.isNullOrBlank()) {
            Text(
                text = card.subtitle,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 12.sp
            )
        }
    } else {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (!card.director.isNullOrBlank()) {
                MetaItemRow(
                    icon = Icons.Default.TheaterComedy,
                    text = card.director,
                    accentColor = accentColor
                )
            }
            if (!card.saga.isNullOrBlank()) {
                MetaItemRow(
                    icon = Icons.Default.Movie,
                    text = card.saga,
                    accentColor = accentColor
                )
            }
        }
    }
}

@Composable
private fun MetaItemRow(
    icon: ImageVector,
    text: String,
    accentColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
