package com.saturne.cut.ui.screens.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.AppTopBarNavigation
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.screens.profile.ProfileLabels

private val ROW_VERTICAL_PADDING = 10.dp
private val ROW_LOADER_SIZE = 20.dp
/** Hauteur de la ligne du rôle et retrait de son texte, alignés sur ceux du lien des autres comptes. */
private val SELF_ROLE_MIN_HEIGHT = 48.dp
private val SELF_ROLE_PADDING = 12.dp
private const val DIVIDER_ALPHA = 0.5f

/** Gestion des rôles (administrateurs) : comptes par pages de 50, rôle modifiable par un menu. */
@Composable
fun RoleAdminScreen(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: RoleAdminViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    // Une seule fois par ouverture : une rotation garde la liste déjà chargée
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            viewModel.onOpened()
        }
    }
    RoleAdminContent(state, onClose, viewModel::onRoleChange, viewModel::onLoadMore, viewModel::onOpened, modifier)
}

@Composable
private fun RoleAdminContent(
    state: RoleAdminUiState,
    onBack: () -> Unit,
    onRoleChange: (String, Role) -> Unit,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CutTabScaffold(
        modifier,
        topBar = { AppTopBar(stringResource(R.string.role_admin_title), navigation = AppTopBarNavigation.Back(onBack)) },
    ) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = SheetSpacing.Horizontal)) {
            items(state.users, key = { it.uid }) { user ->
                UserRoleRow(
                    user = user,
                    isSelf = user.uid == state.selfUid,
                    enabled = RoleAdminRules.canEdit(state, user.uid),
                    updating = user.uid == state.updatingUid,
                    onRoleChange = { role -> onRoleChange(user.uid, role) },
                )
                HorizontalDivider(color = BattleColors.CinemaSilverDark.copy(alpha = DIVIDER_ALPHA))
            }
            item { ListFooter(state, onLoadMore, onRetry) }
        }
    }
}

/** Bas de liste : attente, erreur, page suivante, ou rien quand tout est chargé. */
@Composable
private fun ListFooter(state: RoleAdminUiState, onLoadMore: () -> Unit, onRetry: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = SheetSpacing.Section), horizontalAlignment = Alignment.CenterHorizontally) {
        state.error?.let { SheetError(it) }
        when {
            state.loading -> CircularProgressIndicator(color = BattleColors.Gold)
            // Première page en échec : pas de curseur, on recommence depuis le début
            state.users.isEmpty() && state.error != null -> SheetLinkButton("Réessayer", onRetry, color = BattleColors.Gold)
            state.users.isEmpty() -> SheetBody("Aucun compte.", fontSize = 15.sp)
            state.canLoadMore -> SheetLinkButton("Afficher plus", onLoadMore, color = BattleColors.Gold)
        }
    }
}

/** Un compte : pseudo, e-mail et méthode de connexion (deux comptes peuvent partager un e-mail), puis son rôle, qui ouvre le menu des rôles. Son propre rôle n'est qu'affiché. */
@Composable
private fun UserRoleRow(user: UserProfile, isSelf: Boolean, enabled: Boolean, updating: Boolean, onRoleChange: (Role) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(vertical = ROW_VERTICAL_PADDING), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                if (isSelf) "${user.displayName} (vous)" else user.displayName,
                color = BattleColors.OnDark, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(ProfileLabels.accountLine(user.email, user.authMethod), style = SheetText.HeaderDetail, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            when {
                updating -> CircularProgressIndicator(color = BattleColors.Gold, strokeWidth = 2.dp, modifier = Modifier.size(ROW_LOADER_SIZE))
                // Son propre rôle se lit sans se modifier : une simple étiquette, plutôt qu'un lien désactivé peu lisible
                isSelf -> Text(
                    ProfileLabels.role(user.role),
                    style = SheetText.HeaderLabel,
                    modifier = Modifier.heightIn(min = SELF_ROLE_MIN_HEIGHT).wrapContentHeight().padding(horizontal = SELF_ROLE_PADDING),
                )
                else -> SheetLinkButton(ProfileLabels.role(user.role), onClick = { menuOpen = true }, enabled = enabled, color = BattleColors.Gold)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                Role.entries.forEach { role ->
                    DropdownMenuItem(
                        text = { Text(ProfileLabels.role(role)) },
                        enabled = role != user.role,
                        onClick = {
                            menuOpen = false
                            onRoleChange(role)
                        },
                    )
                }
            }
        }
    }
}
