package com.saturne.cut.ui.components.sheet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.mythic.MythTitleBrush

/** Couleurs des écrans de compte, autour du visuel de la fiche. */
object SheetColors {
    /** Fond des écrans (celui de la galerie). */
    val Background = Color(0xFF0E0C14)

    /** Teinte du losange des titres de rubrique. */
    val Accent = BattleColors.CinemaAmber

    /** Messages d'erreur, lisibles sur fond sombre. */
    val Error = BattleColors.MythicGlow

    /** Action irréversible (suppression du compte). */
    val Danger = BattleColors.MythicPale

    /** Texte principal sur fond sombre. Alias : les composants partagés n'importent pas la palette du combat. */
    val OnDark = BattleColors.OnDark

    /** Or vif des indicateurs de chargement et des actions mises en avant. Même raison que [OnDark]. */
    val Gold = BattleColors.Gold

    /** Liseré d'un champ ou d'un bouton au repos, assez contrasté sur fond sombre (≥ 3:1). Même raison que [OnDark]. */
    val Outline = BattleColors.CinemaSilverDark
}

private val BUTTON_CORNER = 10.dp
private val BUTTON_MIN_HEIGHT = 48.dp
private val BUTTON_BORDER_WIDTH = 1.dp
private val BUSY_INDICATOR_SIZE = 20.dp
private const val DISABLED_ALPHA = 0.4f

/** Opacité d'un lien désactivé, celle des contenus désactivés de Material. */
private const val LINK_DISABLED_ALPHA = 0.38f

/**
 * Bouton principal : libellé doré en capitales dans un cadre doré. [busy] remplace le libellé par une attente ; TalkBack
 * lit alors le libellé suivi de « En cours ».
 */
@Composable
fun SheetPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    /** Ligne en dessous du libellé, plus petite (par exemple un montant en billets). */
    subline: (@Composable () -> Unit)? = null,
) {
    SheetPrimaryButton(onClick, modifier, enabled, busy) { labelModifier ->
        Column(labelModifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text.uppercase(), style = SheetText.Action, textAlign = TextAlign.Center)
            subline?.invoke()
        }
    }
}

/**
 * Bouton principal au libellé libre (texte et icône, par exemple un prix) : [label] reçoit un modificateur qui le rend
 * invisible pendant l'attente tout en gardant sa place ; il doit porter lui-même sa description pour TalkBack.
 */
@Composable
fun SheetPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    label: @Composable (Modifier) -> Unit,
) {
    val shape = RoundedCornerShape(BUTTON_CORNER)
    val busyLabel = stringResource(R.string.action_busy)
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = BUTTON_MIN_HEIGHT)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .border(BorderStroke(BUTTON_BORDER_WIDTH, MythTitleBrush), shape)
            .clickable(enabled = enabled && !busy, role = Role.Button, onClick = onClick)
            .semantics { if (busy) stateDescription = busyLabel }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Pendant l'attente, le libellé reste en place, invisible : TalkBack le lit encore et le bouton garde sa taille
        label(Modifier.alpha(if (busy) 0f else 1f))
        if (busy) {
            CircularProgressIndicator(color = BattleColors.Gold, strokeWidth = 2.dp, modifier = Modifier.size(BUSY_INDICATOR_SIZE))
        }
    }
}

/** Action secondaire discrète (lien) ; [color] permet de marquer une action dangereuse. */
@Composable
fun SheetLinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = SheetSoft,
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = modifier) {
        // La couleur imposée au texte masquerait sinon l'état désactivé du bouton
        Text(text, color = if (enabled) color else color.copy(alpha = LINK_DISABLED_ALPHA), fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

/** Champ de saisie aux couleurs de la fiche. [password] masque la saisie. */
@Composable
fun SheetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    /** Action de la touche du clavier ([imeAction]) ; par défaut, celle du système. */
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    /** Aide affichée sous le champ ; null : aucune. */
    supportingText: String? = null,
    /** Saisie refusée : liseré rouge, et [supportingText] (le message d'erreur) annoncé tout de suite par TalkBack. */
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            capitalization = capitalization,
            keyboardType = if (password) KeyboardType.Password else keyboardType,
            imeAction = imeAction,
        ),
        keyboardActions = keyboardActions,
        supportingText = supportingText?.let { text ->
            {
                if (isError) {
                    Text(text, color = SheetColors.Error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
                } else {
                    Text(text, color = SheetSoft)
                }
            }
        },
        isError = isError,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = BattleColors.OnDark,
            unfocusedTextColor = BattleColors.OnDark,
            disabledTextColor = SheetSoft,
            focusedBorderColor = BattleColors.Gold,
            unfocusedBorderColor = BattleColors.CinemaSilverDark,
            focusedLabelColor = BattleColors.Gold,
            unfocusedLabelColor = SheetSoft,
            cursorColor = BattleColors.Gold,
            errorBorderColor = SheetColors.Error,
            errorLabelColor = SheetColors.Error,
            errorTextColor = BattleColors.OnDark,
            errorCursorColor = SheetColors.Error,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Message d'erreur centré. */
@Composable
fun SheetError(message: String, modifier: Modifier = Modifier) {
    Text(message, color = SheetColors.Error, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = modifier.fillMaxWidth())
}
