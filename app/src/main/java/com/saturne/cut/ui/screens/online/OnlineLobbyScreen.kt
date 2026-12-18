package com.saturne.cut.ui.screens.online

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetTextField

/** Largeur maximale du contenu du salon, pour rester lisible sur tablette. */
private val LobbyMaxWidth = 420.dp
/** Hauteur des boutons principaux du salon (au-dessus des 48 dp d'une cible tactile). */
private val LobbyButtonHeight = 56.dp
private val LobbySpacing = 16.dp

/**
 * Salon du combat en ligne : créer un salon et partager son code, rejoindre un ami par code, reprendre un match en cours.
 * Quand le match est prêt, [onLaunch] le reçoit une seule fois. [onExit] : retour au menu (le salon en cours est annulé).
 */
@Composable
fun OnlineLobbyScreen(
    onLaunch: (LobbyLaunch) -> Unit,
    onExit: () -> Unit,
    onEditDeck: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnlineLobbyViewModel = onlineLobbyViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    // Amis écoutés pendant l'affichage seulement : la partie lancée quitte l'écran sans passer par onLeave
    DisposableEffect(viewModel) {
        viewModel.onOpen()
        onDispose(viewModel::onHidden)
    }
    val launched by rememberUpdatedState(onLaunch)
    LaunchedEffect(state.launch) {
        val launch = state.launch ?: return@LaunchedEffect
        launched(launch)
        viewModel.onLaunchHandled()
    }
    val actions = remember(viewModel, onExit, onEditDeck) {
        LobbyActions(
            onCodeChange = viewModel::onCodeChange, onCreate = viewModel::onCreateLobby, onJoin = viewModel::onJoin,
            onResume = viewModel::onResumeMatch, onDiscard = viewModel::onDiscardSaved, onCancel = viewModel::onCancel,
            onDismissError = viewModel::onDismissError,
            onAcceptInvite = viewModel::onAcceptInvite, onDeclineInvite = viewModel::onDeclineInvite,
            onInviteFriend = viewModel::onInviteFriend, onDismissInviteNotice = viewModel::onDismissInviteNotice,
            onBack = { viewModel.onLeave(); onExit() },
            onEditDeck = { viewModel.onLeave(); onEditDeck() },
        )
    }
    BackHandler(onBack = actions.onBack)
    OnlineLobbyContent(state, actions, modifier)
}

/** Le ViewModel du salon, construit avec les dépendances de l'app. */
@Composable
private fun onlineLobbyViewModel(): OnlineLobbyViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel { OnlineLobbyViewModel.create(context) }
}

/** Intentions de l'écran du salon. */
internal class LobbyActions(
    val onCodeChange: (String) -> Unit = {},
    val onCreate: () -> Unit = {},
    val onJoin: () -> Unit = {},
    val onResume: () -> Unit = {},
    val onDiscard: () -> Unit = {},
    val onCancel: () -> Unit = {},
    val onDismissError: () -> Unit = {},
    val onBack: () -> Unit = {},
    val onEditDeck: () -> Unit = {},
    val onAcceptInvite: (GameInvite) -> Unit = {},
    val onDeclineInvite: (GameInvite) -> Unit = {},
    val onInviteFriend: (uid: String) -> Unit = {},
    val onDismissInviteNotice: () -> Unit = {},
)

@Composable
internal fun OnlineLobbyContent(state: OnlineLobbyUiState, actions: LobbyActions, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(BattleColors.Ink)) {
        BattleBackdrop(Modifier.fillMaxSize())
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                // Clavier ouvert : le champ du code et « Rejoindre » restent atteignables en faisant défiler
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LobbyHeader(actions.onBack)
            Column(
                Modifier.fillMaxWidth().widthIn(max = LobbyMaxWidth).padding(top = 8.dp, bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LobbySpacing),
            ) {
                state.error?.let { ErrorCard(it, actions.onDismissError) }
                if (state.step == LobbyStep.Home) {
                    LobbyInvitesSection(state, actions)
                    HomeContent(state, actions)
                } else {
                    StepContent(state.step, actions)
                    LobbyInviteFriends(state, actions)
                }
            }
        }
    }
}

@Composable
private fun LobbyHeader(onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // IconButton : cible tactile de 48 dp
        IconButton(onClick = onBack) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.online_lobby_back),
                tint = BattleColors.OnDark,
            )
        }
        Text(
            stringResource(R.string.online_lobby_title), color = BattleColors.Gold, fontSize = 22.sp, lineHeight = 28.sp,
            fontWeight = FontWeight.Black, modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() },
        )
    }
}

/** Accueil du salon, selon les droits : créer, rejoindre, reprendre ; ou ce qui empêche de jouer. */
@Composable
private fun HomeContent(state: OnlineLobbyUiState, actions: LobbyActions) {
    when (state.access) {
        LobbyAccess.CHECKING -> Busy(stringResource(R.string.online_lobby_checking))
        LobbyAccess.NO_ACCOUNTS -> SheetBody(stringResource(R.string.online_lobby_no_accounts), fontSize = 16.sp)
        LobbyAccess.NOT_SIGNED_IN -> SheetBody(stringResource(R.string.online_lobby_not_signed_in), fontSize = 16.sp)
        LobbyAccess.DECK_NOT_READY -> {
            state.resumable?.let { ResumeCard(it, actions) }
            SheetBody(stringResource(R.string.online_lobby_deck_not_ready), fontSize = 16.sp)
            SlantedButton(
                stringResource(R.string.online_lobby_edit_deck), actions.onEditDeck, SlantedVariant.ACTION,
                Modifier.fillMaxWidth().heightIn(min = LobbyButtonHeight), leaning = false,
            )
        }
        LobbyAccess.READY -> {
            state.resumable?.let { ResumeCard(it, actions) }
            SheetBody(stringResource(R.string.online_lobby_intro), fontSize = 16.sp)
            SlantedButton(
                stringResource(R.string.online_lobby_create), actions.onCreate, SlantedVariant.ACTION,
                Modifier.fillMaxWidth().heightIn(min = LobbyButtonHeight), leaning = false,
            )
            JoinBlock(state, actions)
        }
    }
}

/** Saisie du code d'un ami : majuscules, clavier sans suggestions, « Rejoindre » depuis le clavier. */
@Composable
private fun JoinBlock(state: OnlineLobbyUiState, actions: LobbyActions) {
    Column(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.online_lobby_join_title), color = BattleColors.OnDark, fontSize = 18.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.fillMaxWidth().semantics { heading() },
        )
        SheetTextField(
            state.codeInput, actions.onCodeChange, stringResource(R.string.online_lobby_code_label),
            keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go, capitalization = KeyboardCapitalization.Characters,
            keyboardActions = KeyboardActions(onGo = { if (state.codeComplete) actions.onJoin() }),
            supportingText = pluralStringResource(R.plurals.online_lobby_code_supporting, OnlineProtocol.CODE_LENGTH, OnlineProtocol.CODE_LENGTH),
        )
        SlantedButton(
            stringResource(R.string.online_lobby_join), actions.onJoin, SlantedVariant.ACTION,
            Modifier.fillMaxWidth().heightIn(min = LobbyButtonHeight), leaning = false, enabled = state.codeComplete,
        )
    }
}

/** Le match enregistré sur l'appareil : le reprendre, ou l'abandonner. */
@Composable
private fun ResumeCard(code: String, actions: LobbyActions) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)), shape)
            .border(1.5.dp, BattleColors.Gold.copy(alpha = 0.8f), shape)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.online_lobby_resume_title), color = BattleColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.semantics { heading() },
        )
        SheetBody(stringResource(R.string.online_lobby_resume_text, code), fontSize = 15.sp)
        SlantedButton(
            stringResource(R.string.online_lobby_resume), actions.onResume, SlantedVariant.ACTION,
            Modifier.fillMaxWidth().heightIn(min = LobbyButtonHeight), leaning = false,
        )
        SheetLinkButton(stringResource(R.string.online_lobby_discard), actions.onDiscard, Modifier.heightIn(min = 48.dp))
    }
}

/** Étapes en cours : création, attente (code à partager), arrivée, préparation, reprise. */
@Composable
private fun StepContent(step: LobbyStep, actions: LobbyActions) {
    when (step) {
        LobbyStep.Home -> Unit
        LobbyStep.Creating -> BusyWithCancel(stringResource(R.string.online_lobby_creating), actions.onCancel)
        LobbyStep.Joining -> BusyWithCancel(stringResource(R.string.online_lobby_joining), actions.onCancel)
        LobbyStep.Resuming -> BusyWithCancel(stringResource(R.string.online_lobby_resuming), actions.onCancel)
        LobbyStep.Starting -> Busy(stringResource(R.string.online_lobby_starting))
        is LobbyStep.Hosting -> {
            LobbyCodeCard(step.code)
            Busy(stringResource(R.string.online_lobby_waiting_guest))
            SheetBody(pluralStringResource(R.plurals.online_lobby_expiry, OnlineProtocol.LOBBY_TTL_MIN, OnlineProtocol.LOBBY_TTL_MIN), fontSize = 14.sp)
            SheetLinkButton(stringResource(R.string.online_lobby_cancel), actions.onCancel, Modifier.heightIn(min = 48.dp))
        }
        is LobbyStep.AwaitingHost -> BusyWithCancel(
            stringResource(R.string.online_lobby_awaiting_host, step.hostName), actions.onCancel,
            stringResource(R.string.online_lobby_leave),
        )
    }
}

@Composable
private fun BusyWithCancel(text: String, onCancel: () -> Unit, cancelLabel: String = stringResource(R.string.online_lobby_cancel)) {
    Busy(text)
    SheetLinkButton(cancelLabel, onCancel, Modifier.heightIn(min = 48.dp))
}

/** Attente : l'indicateur et ce qui se passe, annoncé par TalkBack quand le texte change. */
@Composable
private fun Busy(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
    ) {
        CircularProgressIndicator(Modifier.size(22.dp), color = BattleColors.Gold, strokeWidth = 2.5.dp)
        Text(text, color = BattleColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Start)
    }
}

@Composable
private fun ErrorCard(error: LobbyError, onDismiss: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(BattleColors.Ink.copy(alpha = 0.9f), shape)
            .border(1.dp, SheetColors.Error, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(messageOf(error)), color = BattleColors.OnDark, fontSize = 15.sp, textAlign = TextAlign.Center)
        SheetLinkButton(stringResource(R.string.online_lobby_dismiss), onDismiss, Modifier.heightIn(min = 48.dp), color = BattleColors.Gold)
    }
}

private fun messageOf(error: LobbyError): Int = when (error) {
    LobbyError.MatchClosed -> R.string.online_error_match_closed
    is LobbyError.Online -> when (error.error) {
        OnlineError.CODE_TAKEN -> R.string.online_error_code_taken
        OnlineError.CODE_UNKNOWN -> R.string.online_error_code_unknown
        OnlineError.MATCH_FULL -> R.string.online_error_match_full
        OnlineError.EXPIRED -> R.string.online_error_expired
        OnlineError.VERSION_MISMATCH -> R.string.online_error_version_mismatch
        OnlineError.INVALID_DECK -> R.string.online_error_invalid_deck
        OnlineError.HOST_SILENT -> R.string.online_error_host_silent
        OnlineError.NETWORK -> R.string.online_error_network
        OnlineError.NOT_SIGNED_IN -> R.string.online_error_not_signed_in
    }
}

@Preview(widthDp = 360, heightDp = 640, name = "Salon : accueil")
@Composable
private fun LobbyHomePreview() = OnlineLobbyContent(
    OnlineLobbyUiState(access = LobbyAccess.READY, codeInput = "ABC2", resumable = "XK7P9Q"), LobbyActions(),
)

@Preview(widthDp = 360, heightDp = 640, fontScale = 2f, name = "Salon : attente de l'invité, police 200 %")
@Composable
private fun LobbyHostingPreview() = OnlineLobbyContent(
    OnlineLobbyUiState(access = LobbyAccess.READY, step = LobbyStep.Hosting("ABC234")), LobbyActions(),
)

@Preview(widthDp = 360, heightDp = 640, name = "Salon : erreur de version")
@Composable
private fun LobbyErrorPreview() = OnlineLobbyContent(
    OnlineLobbyUiState(access = LobbyAccess.READY, error = LobbyError.Online(OnlineError.VERSION_MISMATCH)), LobbyActions(),
)
