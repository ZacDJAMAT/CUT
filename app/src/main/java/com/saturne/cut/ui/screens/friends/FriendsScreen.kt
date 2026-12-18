package com.saturne.cut.ui.screens.friends

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.AppTopBarNavigation
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.screens.friends.components.AddFriendBlock
import com.saturne.cut.ui.screens.friends.components.FriendCodeCard
import com.saturne.cut.ui.screens.friends.components.FriendList
import com.saturne.cut.ui.screens.friends.components.FriendsDialogs
import com.saturne.cut.ui.screens.friends.components.FriendsNoticeCard
import com.saturne.cut.ui.screens.friends.components.IncomingRequests
import com.saturne.cut.ui.screens.friends.components.OutgoingRequests

/** Largeur maximale du contenu, comme le profil : il reste lisible sur tablette. */
private val FRIENDS_MAX_WIDTH = 520.dp

/**
 * Écran Amis, ouvert depuis le Profil : mon code, ajout par code, demandes, liste d'amis. [onClose] ramène au Profil
 * (flèche de la barre et geste retour).
 */
@Composable
fun FriendsScreen(onClose: () -> Unit, modifier: Modifier = Modifier, viewModel: FriendsViewModel = friendsViewModel()) {
    val state by viewModel.uiState.collectAsState()
    // Écoutes ouvertes pendant l'affichage seulement ; un autre compte retrouve un écran vierge
    DisposableEffect(viewModel) {
        viewModel.onOpen()
        onDispose(viewModel::onClose)
    }
    BackHandler(onBack = onClose)
    val actions = remember(viewModel, onClose) {
        FriendsActions(
            onBack = onClose, onCodeChange = viewModel::onCodeChange, onSend = viewModel::onSend,
            onAccept = viewModel::onAccept, onDecline = viewModel::onDecline, onCancel = viewModel::onCancel,
            onRemove = viewModel::onRemoveClick, onConfirmRemove = viewModel::onConfirmRemove,
            onDismissRemove = viewModel::onDismissRemove, onReload = viewModel::onReload,
            onRetry = viewModel::onRetry, onDismissNotice = viewModel::onDismissNotice,
        )
    }
    FriendsContent(state, actions, modifier)
}

/** Le ViewModel de l'écran, construit avec les dépendances de l'app. */
@Composable
private fun friendsViewModel(): FriendsViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel { FriendsViewModel.create(context) }
}

/** Intentions de l'écran Amis. */
internal class FriendsActions(
    val onBack: () -> Unit,
    val onCodeChange: (String) -> Unit,
    val onSend: () -> Unit,
    val onAccept: (FriendRequest) -> Unit,
    val onDecline: (FriendRequest) -> Unit,
    val onCancel: (String) -> Unit,
    val onRemove: (Friend) -> Unit,
    val onConfirmRemove: () -> Unit,
    val onDismissRemove: () -> Unit,
    val onReload: () -> Unit,
    val onRetry: () -> Unit,
    val onDismissNotice: () -> Unit,
)

@Composable
internal fun FriendsContent(state: FriendsUiState, actions: FriendsActions, modifier: Modifier = Modifier) {
    CutTabScaffold(
        modifier,
        topBar = { AppTopBar(stringResource(R.string.friends_title), navigation = AppTopBarNavigation.Back(actions.onBack)) },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                // Clavier ouvert : le champ du code et « Envoyer » restent atteignables en faisant défiler
                .imePadding()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = FRIENDS_MAX_WIDTH)
                    .fillMaxWidth()
                    .padding(horizontal = SheetSpacing.Horizontal, vertical = SheetSpacing.Section),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(SheetSpacing.Section),
            ) {
                when (state.access) {
                    FriendsAccess.CHECKING -> Busy(stringResource(R.string.friends_checking))
                    FriendsAccess.NO_ACCOUNTS -> SheetBody(stringResource(R.string.friends_no_accounts), fontSize = 16.sp)
                    FriendsAccess.NOT_SIGNED_IN -> SheetBody(stringResource(R.string.friends_not_signed_in), fontSize = 16.sp)
                    FriendsAccess.READY -> ReadyContent(state, actions)
                }
            }
        }
    }
    FriendsDialogs(state.confirmRemove, actions.onConfirmRemove, actions.onDismissRemove)
}

@Composable
private fun ReadyContent(state: FriendsUiState, actions: FriendsActions) {
    FriendCodeCard(state.myCode, actions.onReload)
    AddFriendBlock(state.codeInput, state.codeComplete, state.sending, state.codeError, actions.onCodeChange, actions.onSend)
    // Juste sous l'envoi, ramené à l'écran quand il apparaît ; une erreur de code s'affiche sous le champ à la place
    val notice = state.notice?.takeIf { state.codeError == null }
    val noticeView = remember { BringIntoViewRequester() }
    LaunchedEffect(notice) { if (notice != null) noticeView.bringIntoView() }
    notice?.let { FriendsNoticeCard(it, actions.onRetry, actions.onDismissNotice, Modifier.bringIntoViewRequester(noticeView)) }
    when (state.lists) {
        FriendsLists.LOADING -> Busy(stringResource(R.string.friends_checking))
        FriendsLists.FAILED -> {
            SheetError(stringResource(R.string.friends_lists_failed))
            SheetLinkButton(stringResource(R.string.action_retry), actions.onReload, Modifier.heightIn(min = 48.dp), color = SheetColors.Gold)
        }
        FriendsLists.READY -> {
            if (state.incoming.isNotEmpty()) IncomingRequests(state.incoming, state.pending, actions.onAccept, actions.onDecline)
            if (state.outgoing.isNotEmpty()) OutgoingRequests(state.outgoing, state.pending, actions.onCancel)
            if (state.friends.isEmpty()) {
                SheetBody(stringResource(R.string.friends_empty), fontSize = 15.sp, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                FriendList(state.friends, state.pending, actions.onRemove)
            }
        }
    }
}

/** Attente : l'indicateur et ce qui se passe, annoncé poliment par TalkBack. */
@Composable
private fun Busy(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        CircularProgressIndicator(Modifier.padding(2.dp), color = SheetColors.Gold, strokeWidth = 2.5.dp)
        Text(text, color = SheetColors.OnDark, fontSize = 16.sp)
    }
}
