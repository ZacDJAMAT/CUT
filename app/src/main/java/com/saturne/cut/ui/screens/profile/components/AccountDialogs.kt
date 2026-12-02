package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.components.sheet.SheetTextField
import com.saturne.cut.ui.screens.profile.ProfileDialog

private val DIALOG_CONTENT_SPACING = 12.dp

/** Callbacks des dialogues du profil, regroupés pour garder une signature lisible. */
data class AccountDialogActions(
    val onNameDraftChange: (String) -> Unit,
    val onSaveName: () -> Unit,
    val onConfirmSignOut: () -> Unit,
    val onDeletePasswordChange: (String) -> Unit,
    val onConfirmDelete: () -> Unit,
    /** Confirmation de la suppression d'un compte Google : ouvre le sélecteur de comptes Google. */
    val onConfirmDeleteWithGoogle: () -> Unit,
    val onDismiss: () -> Unit,
)

/** Affiche le dialogue ouvert, s'il y en a un. */
@Composable
fun AccountDialogs(dialog: ProfileDialog?, busy: Boolean, actions: AccountDialogActions) {
    when (dialog) {
        null -> Unit
        is ProfileDialog.EditName -> SheetDialog(
            title = "Modifier le pseudo",
            confirmLabel = "Enregistrer",
            onConfirm = actions.onSaveName,
            onDismiss = actions.onDismiss,
            busy = busy,
        ) {
            SheetTextField(dialog.draft, actions.onNameDraftChange, "Pseudo", enabled = !busy, imeAction = ImeAction.Done)
            SheetBody(
                "Entre ${DisplayNameRules.MIN_LENGTH_CHARS} et ${DisplayNameRules.MAX_LENGTH_CHARS} caractères.",
                fontSize = 13.sp,
            )
            dialog.error?.let { SheetError(it) }
        }
        is ProfileDialog.PendingSignOut -> SheetDialog(
            title = "Cartes non sauvegardées",
            confirmLabel = "Se déconnecter",
            onConfirm = actions.onConfirmSignOut,
            onDismiss = actions.onDismiss,
            busy = busy,
            danger = true,
        ) {
            SheetBody(pendingCardsMessage(dialog.pendingCards), fontSize = 15.sp)
        }
        is ProfileDialog.DeleteAccount -> SheetDialog(
            title = "Supprimer le compte",
            confirmLabel = if (dialog.withGoogle) "Confirmer avec Google" else "Supprimer",
            onConfirm = if (dialog.withGoogle) actions.onConfirmDeleteWithGoogle else actions.onConfirmDelete,
            onDismiss = actions.onDismiss,
            busy = busy,
            danger = true,
        ) {
            SheetBody(
                "Votre compte, votre profil et votre collection en ligne seront définitivement effacés. " +
                    if (dialog.withGoogle) "Confirmez avec votre compte Google." else "Confirmez avec votre mot de passe.",
                fontSize = 15.sp,
            )
            // Un compte Google n'a pas de mot de passe CUT : Google confirme l'identité à sa place
            if (!dialog.withGoogle) {
                SheetTextField(
                    dialog.password, actions.onDeletePasswordChange, "Mot de passe",
                    enabled = !busy, password = true, imeAction = ImeAction.Done,
                )
            }
            dialog.error?.let { SheetError(it) }
        }
    }
}

/** Accord du nombre : « 1 carte n'est pas encore sauvegardée », « 3 cartes ne sont pas encore sauvegardées ». */
internal fun pendingCardsMessage(count: Int): String {
    val cards = if (count > 1) "$count cartes ne sont pas encore sauvegardées" else "$count carte n'est pas encore sauvegardée"
    return "$cards dans votre compte. Se déconnecter quand même ? Elles seront perdues."
}

/** Dialogue sombre au style de la fiche ; [danger] colore l'action de confirmation. */
@Composable
private fun SheetDialog(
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
