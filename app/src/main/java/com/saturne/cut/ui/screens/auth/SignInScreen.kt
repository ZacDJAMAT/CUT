package com.saturne.cut.ui.screens.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTextField
import com.saturne.cut.ui.components.sheet.SheetTitle

/** Largeur maximale du formulaire : il reste lisible sur tablette. */
private val FORM_MAX_WIDTH = 420.dp
private val FIELD_SPACING = 12.dp
private val SEPARATOR_TEXT_PADDING = 12.dp
private val SEPARATOR_TEXT_SIZE = 14.sp

/**
 * Connexion au compte CUT, création d'un compte, ou connexion avec Google : au démarrage (connexion obligatoire, [title]
 * = nom de l'app, [bottomInsets] = barres système à éviter en plein écran) ou dans l'onglet Profil d'un invité. Le bouton Google n'apparaît que si la build est configurée pour Google.
 */
@Composable
fun SignInScreen(
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.tab_profile),
    bottomInsets: WindowInsets = WindowInsets(0),
    viewModel: SignInViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val onGoogle = rememberGoogleSignInLauncher(
        onStarted = viewModel::onGoogleRequestStarted,
        onResult = viewModel::onGoogleResult,
    )
    SignInContent(
        state = state,
        onEmailChange = viewModel::onEmailChange,
        onPasswordChange = viewModel::onPasswordChange,
        onDisplayNameChange = viewModel::onDisplayNameChange,
        onModeChange = viewModel::onModeChange,
        onSubmit = viewModel::onSubmit,
        onForgotPassword = viewModel::onForgotPassword,
        onGoogle = onGoogle,
        title = title,
        bottomInsets = bottomInsets,
        modifier = modifier,
    )
}

@Composable
private fun SignInContent(
    state: SignInUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onModeChange: (SignInMode) -> Unit,
    onSubmit: () -> Unit,
    onForgotPassword: () -> Unit,
    onGoogle: (() -> Unit)?,
    title: String,
    bottomInsets: WindowInsets,
    modifier: Modifier = Modifier,
) {
    val signUp = state.mode == SignInMode.SIGN_UP
    // Même barre que la page du profil connecté
    CutTabScaffold(modifier, topBar = { AppTopBar(title) }) {
        Column(
            Modifier
                .fillMaxSize()
                // Avant le clavier : la marge des barres système déjà prise n'est pas comptée deux fois
                .windowInsetsPadding(bottomInsets)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SheetSpacing.Horizontal, vertical = SheetSpacing.Section),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = FORM_MAX_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(SheetSpacing.Section))
                SheetTitle(if (signUp) "Créer un compte CUT" else "Compte CUT", SheetColors.Accent, fontSize = 23.sp)
                SheetBody(
                    if (signUp) stringResource(R.string.sign_up_intro)
                    else "Connectez-vous pour retrouver votre collection sur tous vos appareils.",
                    fontSize = 16.sp,
                )
                Spacer(Modifier.height(SheetSpacing.Section))
                SignInFields(state, onEmailChange, onPasswordChange, onDisplayNameChange)
                Spacer(Modifier.height(SheetSpacing.Section))
                state.error?.let { SheetError(it) }
                state.info?.let { SheetBody(it, fontSize = 14.sp) }
                Spacer(Modifier.height(FIELD_SPACING))
                SheetPrimaryButton(
                    text = if (signUp) "Créer le compte" else "Se connecter",
                    onClick = onSubmit,
                    busy = state.busy,
                )
                Spacer(Modifier.height(FIELD_SPACING))
                if (!signUp) SheetLinkButton("Mot de passe oublié ?", onForgotPassword, enabled = !state.busy)
                SheetLinkButton(
                    text = if (signUp) "Déjà un compte ? Se connecter" else "Pas encore de compte ? En créer un",
                    onClick = { onModeChange(if (signUp) SignInMode.SIGN_IN else SignInMode.SIGN_UP) },
                    enabled = !state.busy,
                    color = SheetSoft,
                )
                // Google crée le compte s'il n'existe pas : le bouton sert en connexion comme en création
                onGoogle?.let { GoogleSection(onClick = it, busy = state.busy) }
            }
        }
    }
}

/** Seconde méthode de connexion, séparée du formulaire par « ou ». */
@Composable
private fun GoogleSection(onClick: () -> Unit, busy: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(FIELD_SPACING))
        OrSeparator()
        Spacer(Modifier.height(FIELD_SPACING))
        SheetPrimaryButton(text = "Continuer avec Google", onClick = onClick, enabled = !busy)
    }
}

/** Filet de part et d'autre de « ou », aux couleurs des champs du formulaire. */
@Composable
private fun OrSeparator() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), color = BattleColors.CinemaSilverDark)
        Text("ou", color = SheetSoft, fontSize = SEPARATOR_TEXT_SIZE, modifier = Modifier.padding(horizontal = SEPARATOR_TEXT_PADDING))
        HorizontalDivider(Modifier.weight(1f), color = BattleColors.CinemaSilverDark)
    }
}

/** Champs du formulaire : le pseudo n'est demandé qu'à la création du compte. */
@Composable
private fun SignInFields(
    state: SignInUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onDisplayNameChange: (String) -> Unit,
) {
    val signUp = state.mode == SignInMode.SIGN_UP
    val enabled = !state.busy
    Column(verticalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        SheetTextField(state.email, onEmailChange, "Adresse e-mail", enabled = enabled, keyboardType = KeyboardType.Email)
        if (signUp) SheetTextField(state.displayName, onDisplayNameChange, "Pseudo", enabled = enabled)
        SheetTextField(
            value = state.password,
            onValueChange = onPasswordChange,
            label = "Mot de passe",
            enabled = enabled,
            password = true,
            imeAction = ImeAction.Done,
        )
    }
}
