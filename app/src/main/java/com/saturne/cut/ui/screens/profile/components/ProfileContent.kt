package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.profile.ProfileIdentity
import com.saturne.cut.ui.screens.profile.ProfileUiState

/** Largeur maximale du profil : il reste lisible sur tablette. */
private val PROFILE_MAX_WIDTH = 520.dp

/** Intentions de la page de profil. */
data class ProfileActions(
    val onEditName: () -> Unit,
    val onEditShowcase: () -> Unit,
    val onOpenFriends: () -> Unit,
    val onManageRoles: () -> Unit,
    val onOpenTestTools: () -> Unit,
    val onRefillPacks: () -> Unit,
    val onSignOut: () -> Unit,
)

/** Page du profil connecté : identité, vitrine, collection, puis compte ; chaque partie est une rubrique de la fiche. */
@Composable
fun ProfileContent(
    state: ProfileUiState,
    identity: ProfileIdentity,
    actions: ProfileActions,
    modifier: Modifier = Modifier,
) {
    ProfilePage(modifier, corner = { FriendsCornerButton(state.friendRequests, actions.onOpenFriends) }) {
        ProfileIdentitySection(identity, actions.onEditName, Modifier.padding(vertical = SheetSpacing.Section), enabled = !state.busy)
        ShowcaseRow(state.showcase, actions.onEditShowcase, Modifier.padding(vertical = SheetSpacing.Section))
        ProfileStatsSection(state.stats, Modifier.padding(vertical = SheetSpacing.Section))
        AccountActionsSection(
            canManageRoles = state.canManageRoles,
            canOpenTestTools = state.canOpenTestTools,
            canRefillPacks = state.canRefillPacks,
            busy = state.busy,
            notice = state.notice,
            onManageRoles = actions.onManageRoles,
            onOpenTestTools = actions.onOpenTestTools,
            onRefillPacks = actions.onRefillPacks,
            onSignOut = actions.onSignOut,
            modifier = Modifier.padding(vertical = SheetSpacing.Section),
        )
    }
}

/** Build sans configuration Firebase : on explique pourquoi l'onglet est vide plutôt que de montrer un formulaire inutilisable. */
@Composable
fun AccountsUnavailableContent(modifier: Modifier = Modifier) {
    ProfilePage(modifier) {
        SheetTitle("Comptes indisponibles", SheetColors.Accent, fontSize = 23.sp)
        SheetBody(
            "Les comptes CUT ne sont pas disponibles dans cette build. Vous jouez en invité : votre collection reste sur cet appareil.",
            fontSize = 16.sp,
        )
    }
}

/** Page de l'onglet Profil : barre du haut fixe, puis colonne défilante centrée. */
@Composable
private fun ProfilePage(modifier: Modifier = Modifier, corner: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    CutTabScaffold(modifier) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.TopCenter,
            ) {
                // Coin haut droit de la page : le bouton défile avec elle, il n'est pas collé à l'écran
                Box(Modifier.widthIn(max = PROFILE_MAX_WIDTH).fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal, vertical = SheetSpacing.Section),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) { content() }
                    Box(Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 4.dp)) { corner() }
                }
            }
        }
    }
}
