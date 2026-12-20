package com.saturne.cut.ui.screens.shop.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetSpacing

/** Opacité de la poignée, discrète sur le fond sombre (comme la feuille « Trier » de la collection). */
private const val DRAG_HANDLE_ALPHA = 0.4f

/**
 * Feuille de la boutique, au style des fiches. Tant que [canClose] est faux (paiement en cours), ni le geste ni
 * « Retour » ne la ferment : l'issue du paiement doit s'y afficher. Le contenu défile seul sur petit écran.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ShopSheetFrame(canClose: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val closable by rememberUpdatedState(canClose)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || closable },
    )
    ModalBottomSheet(
        onDismissRequest = { if (closable) onDismiss() },
        sheetState = sheetState,
        containerColor = SheetColors.Background,
        contentColor = SheetColors.OnDark,
        dragHandle = { BottomSheetDefaults.DragHandle(color = SheetSoft.copy(alpha = DRAG_HANDLE_ALPHA)) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SheetSpacing.Horizontal, vertical = SheetSpacing.Section),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}
