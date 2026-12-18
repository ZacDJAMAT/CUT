package com.saturne.cut.ui.screens.friends.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.screens.profile.components.SheetDialog

/** Confirmation du retrait d'un ami ; rien ne s'affiche sans ami à retirer. */
@Composable
internal fun FriendsDialogs(confirmRemove: Friend?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    if (confirmRemove == null) return
    SheetDialog(
        title = stringResource(R.string.friends_remove_title),
        confirmLabel = stringResource(R.string.friends_remove),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        busy = false,
        danger = true,
    ) {
        SheetBody(stringResource(R.string.friends_remove_text, confirmRemove.name), fontSize = 15.sp)
    }
}
