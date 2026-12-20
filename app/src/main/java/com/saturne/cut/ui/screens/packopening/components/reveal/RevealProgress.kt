package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

/** Hauteur de la ligne de progression : la place qu'elle garde quand elle est cachée (doigt posé, animation). */
internal val RevealProgressHeight = 10.dp

/** Au-delà de ce nombre de cartes, les pastilles déborderaient d'un écran de 360 dp : une barre segmentée les remplace. */
private const val MAX_PROGRESS_DOTS = 10
private val ProgressBarWidth = 240.dp
private val ProgressSegmentSpacing = 2.dp
private val ProgressSegmentHeight = 4.dp
private val ProgressCurrentSegmentHeight = 7.dp

/**
 * Une pastille par carte : couleur de sa rareté une fois révélée, plus grande pour la carte actuelle. Au-delà de
 * [MAX_PROGRESS_DOTS] cartes (ouverture groupée), une barre de segments de largeur fixe, mêmes couleurs.
 */
@Composable
internal fun RevealProgressDots(pack: BoosterPackResult, currentIndex: Int) {
    if (pack.cards.size > MAX_PROGRESS_DOTS) {
        RevealProgressBar(pack, currentIndex)
        return
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        pack.cards.forEachIndexed { index, card ->
            Box(
                modifier = Modifier
                    .size(if (index == currentIndex) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(progressColor(card.rarity, index, currentIndex))
            )
        }
    }
}

/** Barre segmentée : un segment par carte, dans une largeur fixe, plus épais pour la carte actuelle. */
@Composable
private fun RevealProgressBar(pack: BoosterPackResult, currentIndex: Int) {
    Row(
        modifier = Modifier.width(ProgressBarWidth).height(RevealProgressHeight),
        horizontalArrangement = Arrangement.spacedBy(ProgressSegmentSpacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        pack.cards.forEachIndexed { index, card ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (index == currentIndex) ProgressCurrentSegmentHeight else ProgressSegmentHeight)
                    .clip(CircleShape)
                    .background(progressColor(card.rarity, index, currentIndex))
            )
        }
    }
}

/** Couleur de la rareté pour une carte déjà révélée (ou en cours), voile blanc pour les suivantes. */
private fun progressColor(rarity: CardRarity, index: Int, currentIndex: Int): Color =
    if (index <= currentIndex) rarity.toPalette().accent else Color.White.copy(alpha = 0.2f)
