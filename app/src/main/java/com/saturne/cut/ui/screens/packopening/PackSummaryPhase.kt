package com.saturne.cut.ui.screens.packopening

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.components.AppTopBarDefaults
import com.saturne.cut.ui.screens.packopening.components.CatalogTransferAnimation
import com.saturne.cut.ui.screens.packopening.components.PackSummaryView
import com.saturne.cut.ui.screens.packopening.components.SUMMARY_DEFAULT_COLUMNS

/**
 * Bilan du pack, puis envoi des cartes vers l'onglet Collection. Le bilan démarre sous la barre du haut, qui reste
 * affichée par-dessus.
 */
@Composable
internal fun SummaryPhase(
    pack: BoosterPackResult,
    newCardIds: Set<String>,
    isSendingToCatalog: Boolean,
    cardBounds: Map<String, Rect>,
    collectionTabCenter: Offset?,
    onCardBoundsChanged: (String, Rect) -> Unit,
    onSendToCollection: () -> Unit,
    onTransferFinished: () -> Unit,
) {
    // Colonnes réelles du bilan, lues par l'envoi pour placer une carte dont la position n'a pas été mesurée
    var columns by remember { mutableIntStateOf(SUMMARY_DEFAULT_COLUMNS) }
    PackSummaryView(
        pack = pack,
        newCardIds = newCardIds,
        onSendToCollection = onSendToCollection,
        modifier = Modifier
            .fillMaxSize()
            .padding(top = AppTopBarDefaults.Height),
        onCardBoundsChanged = onCardBoundsChanged,
        onColumnCountChanged = { columns = it },
        hideCards = isSendingToCatalog,
    )
    if (isSendingToCatalog) {
        CatalogTransferAnimation(
            pack = pack,
            sourceBounds = cardBounds,
            targetInRoot = collectionTabCenter,
            onFinished = onTransferFinished,
            modifier = Modifier.fillMaxSize(),
            columns = columns,
        )
    }
}
