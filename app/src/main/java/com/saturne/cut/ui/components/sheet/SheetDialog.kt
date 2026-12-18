package com.saturne.cut.ui.components.sheet

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleColors

private val DIALOG_CONTENT_SPACING = 12.dp

/** Dialogue sombre au style de la fiche ; [danger] colore l'action de confirmation. */
@Composable
fun SheetDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    busy: Boolean,
    danger: Boolean = false,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = SheetColors.Background,
        title = { Text(title, style = SheetText.HeaderName) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(DIALOG_CONTENT_SPACING)) { content() } },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !busy) {
                Text(confirmLabel, color = if (danger) SheetColors.Danger else BattleColors.Gold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) { Text("Annuler", color = SheetSoft) }
        },
    )
}
