package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.components.CutCard

@Composable
fun PackSummaryView(
    pack: BoosterPackResult,
    ownedCounts: Map<String, Int>,
    newCardIds: Set<String>,
    onOpenAnother: () -> Unit,
    modifier: Modifier = Modifier,
    onCardBoundsChanged: (String, Rect) -> Unit = { _, _ -> },
    hideCards: Boolean = false,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 0.dp),
        modifier = modifier.graphicsLayer { alpha = if (hideCards) 0f else 1f }
    ) {
        // En-tête : Bilan du Booster (taille réduite, défile avec la page, masqué pendant l'animation finale)
        if (!hideCards) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (pack.isGodPack) "🔥 GOD PACK LÉGENDAIRE !" else "Bilan du Booster (5 cartes)",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Cartes en grille 2 colonnes
        items(pack.slots, key = { it.card.id }) { slot ->
            val isNew = newCardIds.contains(slot.card.id)
            val count = ownedCounts[slot.card.id] ?: 1

            AnimatedVisibility(
                visible = true,
                enter = fadeIn() + scaleIn(initialScale = 0.85f)
            ) {
                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = if (hideCards) {
                        Modifier
                    } else {
                        Modifier.onGloballyPositioned { coordinates ->
                            val position = coordinates.positionInRoot()
                            onCardBoundsChanged(
                                slot.card.id,
                                Rect(
                                    left = position.x,
                                    top = position.y,
                                    right = position.x + coordinates.size.width,
                                    bottom = position.y + coordinates.size.height,
                                ),
                            )
                        }
                    },
                ) {
                    if (!hideCards) {
                        CutCard(
                            card = slot.card,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (isNew) {
                            SummaryNewBadge(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp),
                            )
                        } else {
                            SummaryDuplicateBadge(
                                count = count,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 2.dp, y = (-2).dp),
                            )
                        }
                    }
                }
            }
        }

        // Bouton Ouvrir un autre pack en bas de page (masqué pendant l'animation finale)
        if (!hideCards) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "open_another_button") {
                Button(
                    onClick = onOpenAnother,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFBF9A4A),
                        contentColor = Color(0xFF0A090F)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 0.dp)
                        .height(56.dp),
                    enabled = true,
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OUVRIR UN AUTRE PACK",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}
