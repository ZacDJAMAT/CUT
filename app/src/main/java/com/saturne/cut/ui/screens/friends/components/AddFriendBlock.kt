package com.saturne.cut.ui.screens.friends.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetTextField
import com.saturne.cut.ui.components.sheet.SheetTitle

/**
 * Ajout d'un ami par son code (seule façon d'en ajouter) : saisie en majuscules, clavier sans suggestions, « Envoyer »
 * depuis le clavier une fois le code complet. L'envoi ferme le clavier, pour que le retour (sous ce bloc) se voie.
 * [codeError] : refus qui porte sur le code saisi, affiché sous le champ à la place de l'aide.
 */
@Composable
internal fun AddFriendBlock(
    codeInput: String,
    codeComplete: Boolean,
    sending: Boolean,
    codeError: SocialError?,
    onCodeChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    val send = {
        focus.clearFocus()
        onSend()
    }
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SheetTitle(stringResource(R.string.friends_add_title), SheetColors.Accent)
        SheetTextField(
            codeInput, onCodeChange, stringResource(R.string.friends_add_label),
            enabled = !sending, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Send,
            capitalization = KeyboardCapitalization.Characters,
            keyboardActions = KeyboardActions(onSend = { if (codeComplete) send() }),
            supportingText = codeError?.let { stringResource(friendsErrorMessage(it)) }
                ?: pluralStringResource(R.plurals.friends_add_supporting, FriendCodeRules.LENGTH, FriendCodeRules.LENGTH),
            isError = codeError != null,
        )
        SheetPrimaryButton(stringResource(R.string.friends_add_send), send, enabled = codeComplete, busy = sending)
    }
}
