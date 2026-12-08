package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.profile.ProfileIdentity
import com.saturne.cut.ui.screens.profile.ProfileUiState

/** Largeur maximale du profil : il reste lisible sur tablette. */
private val PROFILE_MAX_WIDTH = 520.dp

/** Même espacement que la rubrique Compte. */
private val TUTORIAL_ROW_SPACING = 8.dp

/** Intentions de la page de profil. */
data class ProfileActions(
    val onEditName: () -> Unit,
    val onEditShowcase: () -> Unit,
    val onManageRoles: () -> Unit,
    val onOpenTestTools: () -> Unit,
    val onSignOut: () -> Unit,
    val onReplayTutorial: () -> Unit = {},
)

/** Page du profil connecté : identité, vitrine, collection, puis compte ; chaque partie est une rubrique de la fiche. */
@Composable
fun ProfileContent(
    state: ProfileUiState,
    identity: ProfileIdentity,
    actions: ProfileActions,
    modifier: Modifier = Modifier,
) {
    ProfilePage(modifier) {
        ProfileIdentitySection(identity, actions.onEditName, Modifier.padding(vertical = SheetSpacing.Section), enabled = !state.busy)
        ShowcaseRow(state.showcase, actions.onEditShowcase, Modifier.padding(vertical = SheetSpacing.Section))
        ProfileStatsSection(state.stats, Modifier.padding(vertical = SheetSpacing.Section))
        ReplayTutorialRow(actions.onReplayTutorial, Modifier.padding(vertical = SheetSpacing.Section), enabled = !state.busy)
        AccountActionsSection(
            canManageRoles = state.canManageRoles,
            canOpenTestTools = state.canOpenTestTools,
            busy = state.busy,
            notice = state.notice,
            onManageRoles = actions.onManageRoles,
            onOpenTestTools = actions.onOpenTestTools,
            onSignOut = actions.onSignOut,
            modifier = Modifier.padding(vertical = SheetSpacing.Section),
        )
    }
}

/** Build sans configuration Firebase : on explique pourquoi l'onglet est vide plutôt que de montrer un formulaire inutilisable. */
@Composable
fun AccountsUnavailableContent(modifier: Modifier = Modifier, onReplayTutorial: () -> Unit = {}) {
    ProfilePage(modifier) {
        SheetTitle("Comptes indisponibles", SheetColors.Accent, fontSize = 23.sp)
        SheetBody(
            "Les comptes CUT ne sont pas disponibles dans cette build. Vous jouez en invité : votre collection reste sur cet appareil.",
            fontSize = 16.sp,
        )
        ReplayTutorialRow(onReplayTutorial, Modifier.padding(vertical = SheetSpacing.Section))
    }
}

/** Rubrique « Tutoriel » : relance la visite guidée de CinéClap, avec « Passer ». */
@Composable
internal fun ReplayTutorialRow(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TUTORIAL_ROW_SPACING),
    ) {
        SheetTitle(stringResource(R.string.profile_tutorial_title), SheetColors.Accent)
        SheetPrimaryButton(stringResource(R.string.tuto_replay), onClick, enabled = enabled)
    }
}

/** Page de l'onglet Profil : barre du haut fixe, puis colonne défilante centrée. */
@Composable
private fun ProfilePage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    CutTabScaffold(modifier, topBar = { AppTopBar(stringResource(R.string.tab_profile)) }) {
        Box(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = PROFILE_MAX_WIDTH).fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal, vertical = SheetSpacing.Section),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) { content() }
        }
    }
}
