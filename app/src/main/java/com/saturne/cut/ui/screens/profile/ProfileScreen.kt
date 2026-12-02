package com.saturne.cut.ui.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.screens.admin.RoleAdminScreen
import com.saturne.cut.ui.screens.auth.GoogleTokenResult
import com.saturne.cut.ui.screens.auth.SignInScreen
import com.saturne.cut.ui.screens.auth.rememberGoogleSignInLauncher
import com.saturne.cut.ui.screens.profile.components.AccountDialogActions
import com.saturne.cut.ui.screens.profile.components.AccountDialogs
import com.saturne.cut.ui.screens.profile.components.AccountsUnavailableContent
import com.saturne.cut.ui.screens.profile.components.ProfileActions
import com.saturne.cut.ui.screens.profile.components.ProfileContent
import com.saturne.cut.ui.screens.profile.showcase.ShowcaseEditorScreen

/** Pages de l'onglet Profil une fois connecté ; un simple état suffit, sans bibliothèque de navigation. */
enum class ProfilePage { HOME, SHOWCASE_EDITOR, ROLE_ADMIN }

/**
 * Onglet Profil : aiguillage selon la session (indisponible, invité → connexion, connecté → profil),
 * puis entre le profil et ses sous-écrans. « Retour » ramène d'un sous-écran au profil.
 */
@Composable
fun ProfileScreen(modifier: Modifier = Modifier, viewModel: ProfileViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    var page by rememberSaveable { mutableStateOf(ProfilePage.HOME) }
    val signedIn = state.phase == ProfilePhase.SIGNED_IN

    // Déconnecté, ou droits d'administration retirés pendant la consultation : retour au profil
    LaunchedEffect(signedIn, state.canManageRoles) {
        if (!signedIn || (page == ProfilePage.ROLE_ADMIN && !state.canManageRoles)) page = ProfilePage.HOME
    }
    BackHandler(enabled = signedIn && page != ProfilePage.HOME) { page = ProfilePage.HOME }
    // Confirmation de la suppression d'un compte Google ; sans configuration Google, l'échec s'affiche dans le dialogue
    val googleReauth = rememberGoogleSignInLauncher(
        onStarted = viewModel::onDeleteGoogleRequestStarted,
        onResult = viewModel::onDeleteGoogleResult,
    ) ?: { viewModel.onDeleteGoogleResult(GoogleTokenResult.Failed(AccountErrorKind.GOOGLE_UNAVAILABLE)) }

    when (state.phase) {
        ProfilePhase.LOADING -> Box(modifier.fillMaxSize().background(SheetColors.Background), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BattleColors.Gold)
        }
        ProfilePhase.UNAVAILABLE -> AccountsUnavailableContent(modifier)
        ProfilePhase.GUEST -> SignInScreen(modifier)
        ProfilePhase.SIGNED_IN -> when (page) {
            ProfilePage.HOME -> SignedInProfile(
                state = state,
                actions = ProfileActions(
                    onEditName = viewModel::onEditNameClick,
                    onEditShowcase = { page = ProfilePage.SHOWCASE_EDITOR },
                    onManageRoles = { page = ProfilePage.ROLE_ADMIN },
                    onResetPassword = viewModel::onResetPasswordClick,
                    onSignOut = viewModel::onSignOutClick,
                    onDeleteAccount = viewModel::onDeleteAccountClick,
                ),
                dialogActions = AccountDialogActions(
                    onNameDraftChange = viewModel::onNameDraftChange,
                    onSaveName = viewModel::onSaveName,
                    onConfirmSignOut = viewModel::onConfirmSignOut,
                    onDeletePasswordChange = viewModel::onDeletePasswordChange,
                    onConfirmDelete = viewModel::onConfirmDelete,
                    onConfirmDeleteWithGoogle = googleReauth,
                    onDismiss = viewModel::onDismissDialog,
                ),
                modifier = modifier,
            )
            ProfilePage.SHOWCASE_EDITOR -> ShowcaseEditorScreen(onClose = { page = ProfilePage.HOME }, modifier)
            ProfilePage.ROLE_ADMIN -> RoleAdminScreen(onClose = { page = ProfilePage.HOME }, modifier)
        }
    }
}

/** Page du profil et ses dialogues : valeurs et callbacks seulement. */
@Composable
private fun SignedInProfile(
    state: ProfileUiState,
    actions: ProfileActions,
    dialogActions: AccountDialogActions,
    modifier: Modifier = Modifier,
) {
    val identity = state.identity ?: return
    ProfileContent(state = state, identity = identity, actions = actions, modifier = modifier)
    AccountDialogs(dialog = state.dialog, busy = state.busy, actions = dialogActions)
}
