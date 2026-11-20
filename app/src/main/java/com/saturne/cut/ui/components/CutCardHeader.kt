package com.saturne.cut.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.theme.RarityPalette

// En-tête de la carte CUT : catégorie, année, rareté, puis titre et record mythique.

@Composable
internal fun CardHeader(
    card: CutCardModel,
    palette: RarityPalette,
    modifier: Modifier = Modifier,
    legendary: LegendaryRevealState? = null
) {
    val showKind = legendary == null || legendary.revealedItems.isNotEmpty()
    val showYear = legendary == null || legendary.revealedItems.size >= 2
    val showRarity = legendary == null || legendary.finished
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Catégorie + Année
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = card.kind.label.uppercase(),
                color = palette.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.fadeVisible(showKind)
            )
            if (!card.kind.isPerson && !card.subtitle.isNullOrBlank()) {
                Text(
                    text = " · ${card.subtitle}",
                    color = palette.accent.copy(alpha = 0.7f),
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fadeVisible(showYear)
                )
            }
        }

        // Losange lumineux + Rareté
        Row(
            modifier = Modifier.fadeVisible(showRarity),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .rotate(45f)
                    .background(palette.accent)
            )
            Text(
                text = card.rarity.label.uppercase(),
                color = palette.accent,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
        }
    }
}

/**
 * Titre qui réduit sa police jusqu'à tenir en entier dans la zone prévue (≈ 2 lignes à 14 sp),
 * pour que la taille de la carte ne change pas quel que soit le titre. En dernier recours
 * (police au plancher, 3 lignes), le texte est tronqué par « … ».
 */
@Composable
private fun AutoSizeTitle(text: String) {
    var fontSize by remember(text) { mutableStateOf(TITLE_MAX_SP) }
    var fits by remember(text) { mutableStateOf(false) }

    Text(
        text = text,
        color = Color(0xFFF4F2EE),
        fontSize = fontSize.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Serif, // Équivalent Georgia / Times New Roman
        textAlign = TextAlign.Center,
        maxLines = TITLE_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        lineHeight = (fontSize * TITLE_LINE_HEIGHT_RATIO).sp,
        onTextLayout = { layout ->
            val tooBig = layout.hasVisualOverflow ||
                layout.lineCount * fontSize * TITLE_LINE_HEIGHT_RATIO > TITLE_HEIGHT_BUDGET_SP
            if (tooBig && fontSize > TITLE_MIN_SP) {
                fontSize = (fontSize - TITLE_STEP_SP).coerceAtLeast(TITLE_MIN_SP)
            } else {
                fits = true
            }
        },
        // Masque les passes de mesure intermédiaires pour éviter un clignotement.
        modifier = Modifier.drawWithContent { if (fits) drawContent() }
    )
}

private const val TITLE_MAX_SP = 14f
private const val TITLE_MIN_SP = 8f
private const val TITLE_STEP_SP = 0.5f
private const val TITLE_MAX_LINES = 3
private const val TITLE_LINE_HEIGHT_RATIO = 1.15f
private const val TITLE_HEIGHT_BUDGET_SP = 36f

@Composable
internal fun CardTitleBlock(
    card: CutCardModel,
    palette: RarityPalette,
    compact: Boolean = false
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compact) 24.dp else 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AutoSizeTitle(text = card.name)

        // Badge de record si la carte est un Mythe
        if (!card.mythRecord.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocalFireDepartment,
                    contentDescription = "Record",
                    tint = palette.accent,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = card.mythRecord,
                    color = palette.accent,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
