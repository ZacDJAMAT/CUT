package com.saturne.cut.ui.screens.online

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.R
import com.saturne.cut.domain.battle.online.ClapStakes
import com.saturne.cut.domain.battle.online.OnlineError
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.ui.components.AppTopBar
import com.saturne.cut.ui.components.AppTopBarNavigation
import com.saturne.cut.ui.components.CutTabScaffold
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetDialog
import com.saturne.cut.ui.screens.battle.menu.VersusScreen
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.social.SocialBusy
import com.saturne.cut.ui.components.toast.LocalToaster
import com.saturne.cut.ui.components.toast.Toast
import com.saturne.cut.ui.components.toast.ToastKind
import com.saturne.cut.ui.screens.friends.FriendsScreen
import com.saturne.cut.ui.screens.friends.FriendsUiState
import com.saturne.cut.ui.screens.friends.FriendsViewModel
import com.saturne.cut.ui.screens.friends.components.FriendsDialogs
import com.saturne.cut.ui.screens.friends.friendsViewModel
import com.saturne.cut.ui.screens.profile.components.FriendsCornerButton
import com.saturne.cut.ui.screens.profile.components.showcaseStage

/** Largeur maximale du contenu du salon, pour rester lisible sur tablette. */
private val LobbyMaxWidth = 520.dp

/**
 * Salon du combat en ligne, sous la même barre que les autres pages : le hub « Jouer avec un ami » (défier un ami, créer un
 * salon, entrer un code, reprendre un match), puis la salle d'attente. La page « Mes amis » s'ouvre depuis le coin de la
 * barre et le retour revient ici. Quand le match est prêt, [onLaunch] le reçoit une seule fois. [onExit] : retour au menu
 * (le salon en cours est annulé).
 */
@Composable
fun OnlineLobbyScreen(
    onLaunch: (LobbyLaunch) -> Unit,
    onExit: () -> Unit,
    onEditDeck: () -> Unit,
    modifier: Modifier = Modifier,
    /** Ouvert depuis « Ajouter » de la page Bataille : « Mes amis » s'affiche d'abord, et sa fermeture quitte le salon. */
    startOnFriends: Boolean = false,
    /** Ouvert par « Jouer » de la page Bataille : la recherche d'adversaire démarre tout de suite. */
    startSearching: Boolean = false,
    viewModel: OnlineLobbyViewModel = onlineLobbyViewModel(),
    friendsViewModel: FriendsViewModel = friendsViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val friends by friendsViewModel.uiState.collectAsState()
    var showFriends by rememberSaveable { mutableStateOf(startOnFriends) }
    var friendsFromHome by rememberSaveable { mutableStateOf(startOnFriends) }
    // Amis écoutés pendant l'affichage seulement : la partie lancée quitte l'écran sans passer par onLeave
    DisposableEffect(viewModel) {
        viewModel.onOpen()
        onDispose(viewModel::onHidden)
    }
    DisposableEffect(friendsViewModel) {
        friendsViewModel.onOpen()
        onDispose(friendsViewModel::onClose)
    }
    var searchStarted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(startSearching) {
        if (startSearching && !searchStarted) { searchStarted = true; viewModel.onFindMatch() }
    }
    // Recherche d'adversaire et application quittée : personne ne jouerait la partie trouvée
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (viewModel.uiState.value.step == LobbyStep.Searching) {
            viewModel.onLeave()
            onExit()
        }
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
            onResume = viewModel::onResumeMatch, onDiscard = viewModel::onDiscardSaved,
            // Le salon s'ouvre depuis la page Bataille : l'annuler y ramène, sans repasser par l'ancien accueil
            onCancel = { viewModel.onLeave(); onExit() },
            onDismissError = viewModel::onDismissError,
            onInviteFriend = viewModel::onInviteFriend, onDismissInviteNotice = viewModel::onDismissInviteNotice,
            onChallenge = viewModel::onChallenge,
            onBack = { viewModel.onLeave(); onExit() },
            onEditDeck = { viewModel.onLeave(); onEditDeck() },
        )
    }
    val friendActions = remember(friendsViewModel) {
        HubFriendActions(
            onOpenFriends = { showFriends = true }, onRemove = friendsViewModel::onRemoveClick,
            onConfirmRemove = friendsViewModel::onConfirmRemove, onDismissRemove = friendsViewModel::onDismissRemove,
        )
    }
    if (showFriends) {
        FriendsScreen(
            onClose = {
                showFriends = false
                if (friendsFromHome) { friendsFromHome = false; actions.onBack() }
            },
            modifier, friendsViewModel,
        )
    } else {
        BackHandler(onBack = actions.onBack)
        OnlineLobbyContent(state, actions, modifier, friends, friendActions)
    }
}

/** Le ViewModel du salon, construit avec les dépendances de l'app. */
@Composable
internal fun onlineLobbyViewModel(): OnlineLobbyViewModel {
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
    val onInviteFriend: (uid: String) -> Unit = {},
    val onDismissInviteNotice: () -> Unit = {},
    val onChallenge: (uid: String) -> Unit = {},
)

/** Intentions du hub qui portent sur les amis : ouvrir « Mes amis », retirer un ami (confirmé par un dialogue). */
internal class HubFriendActions(
    val onOpenFriends: () -> Unit = {},
    val onRemove: (Friend) -> Unit = {},
    val onConfirmRemove: () -> Unit = {},
    val onDismissRemove: () -> Unit = {},
)

@Composable
internal fun OnlineLobbyContent(
    state: OnlineLobbyUiState,
    actions: LobbyActions,
    modifier: Modifier = Modifier,
    friends: FriendsUiState = FriendsUiState(),
    friendActions: HubFriendActions = HubFriendActions(),
) {
    if (state.matchmaking) {
        VersusScreen(state.playerName.orEmpty(), state.searchOpponent, modifier, onCancel = actions.onCancel)
        return
    }
    val home = state.step == LobbyStep.Home
    CutTabScaffold(
        modifier,
        topBar = {
            AppTopBar(
                stringResource(if (home) R.string.online_lobby_title else R.string.online_room_title),
                navigation = AppTopBarNavigation.Back(actions.onBack),
                actions = {
                    // Les amis s'ouvrent depuis l'accueil seulement : en salle d'attente, le salon reste le sujet
                    if (home && state.access in FRIENDS_ACCESS) FriendsCornerButton(friends.incoming.size, friendActions.onOpenFriends)
                },
            )
        },
    ) {
        Column(
            Modifier.fillMaxSize().navigationBarsPadding()
                // Clavier ouvert : le champ du code et « Rejoindre » restent atteignables en faisant défiler
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.widthIn(max = LobbyMaxWidth).fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal, vertical = SheetSpacing.Section),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(SheetSpacing.Section),
                ) {
                    LobbyErrorToast(state.error, actions.onDismissError)
                    if (home) HubContent(state, actions, friends, friendActions) else RoomContent(state, actions)
                }
            }
            if (home) HubBottomBar(state, actions)
        }
    }
    FriendsDialogs(friends.confirmRemove, friendActions.onConfirmRemove, friendActions.onDismissRemove)
}

/** Droits pour lesquels le hub propose les amis : un compte connecté, deck prêt ou non. */
private val FRIENDS_ACCESS = setOf(LobbyAccess.READY, LobbyAccess.DECK_NOT_READY)

/**
 * Le match enregistré sur l'appareil : le reprendre, ou l'abandonner. [staked] : match de la recherche d'adversaire,
 * l'abandon (qui fait perdre la mise) se confirme d'abord. [locked] : je l'ai gagné aux points, le match attend
 * sa fin : pas d'abandon proposé.
 */
@Composable
internal fun ResumeCard(code: String, staked: Boolean, locked: Boolean, actions: LobbyActions) {
    var confirming by rememberSaveable(code) { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().showcaseStage().padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.online_lobby_resume_title), color = SheetColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.semantics { heading() },
        )
        SheetBody(stringResource(R.string.online_lobby_resume_text, code), fontSize = 15.sp)
        SheetPrimaryButton(stringResource(R.string.online_lobby_resume), actions.onResume)
        if (!locked) {
            SheetLinkButton(
                stringResource(R.string.online_lobby_discard),
                { if (staked) confirming = true else actions.onDiscard() },
                Modifier.heightIn(min = 48.dp),
            )
        }
    }
    if (confirming) {
        SheetDialog(
            title = stringResource(R.string.online_lobby_discard_title),
            confirmLabel = stringResource(R.string.online_lobby_discard),
            onConfirm = {
                confirming = false
                actions.onDiscard()
            },
            onDismiss = { confirming = false },
            busy = false,
            danger = true,
        ) {
            SheetBody(stringResource(R.string.online_lobby_discard_staked_text, ClapStakes.BASE), fontSize = 15.sp)
        }
    }
}

/** Attente d'une étape avec « Annuler » (ou [cancelLabel]) dessous. */
@Composable
internal fun BusyWithCancel(text: String, onCancel: () -> Unit, cancelLabel: String = stringResource(R.string.online_lobby_cancel)) {
    SocialBusy(text)
    SheetLinkButton(cancelLabel, onCancel, Modifier.heightIn(min = 48.dp))
}

private fun messageOf(error: LobbyError): Int = when (error) {
    LobbyError.MatchClosed -> R.string.online_error_match_closed
    LobbyError.NoOpponent -> R.string.online_error_no_opponent
    is LobbyError.Online -> when (error.error) {
        OnlineError.CODE_TAKEN -> R.string.online_error_code_taken
        OnlineError.CODE_UNKNOWN -> R.string.online_error_code_unknown
        OnlineError.MATCH_FULL -> R.string.online_error_match_full
        OnlineError.EXPIRED -> R.string.online_error_expired
        OnlineError.VERSION_MISMATCH -> R.string.online_error_version_mismatch
        OnlineError.INVALID_DECK -> R.string.online_error_invalid_deck
        OnlineError.HOST_SILENT -> R.string.online_error_host_silent
        // Jamais rendu au salon (seulement à l'envoi d'un coup) : un message réseau au cas où
        OnlineError.NETWORK, OnlineError.CLAP_UNSEEN -> R.string.online_error_network
        OnlineError.NOT_SIGNED_IN -> R.string.online_error_not_signed_in
        OnlineError.NOT_ENOUGH_BILLETS -> R.string.online_error_not_enough_billets
    }
}

@Preview(widthDp = 360, heightDp = 640, name = "Salon : erreur de version")
@Composable
private fun LobbyErrorPreview() = OnlineLobbyContent(
    OnlineLobbyUiState(access = LobbyAccess.READY, error = LobbyError.Online(OnlineError.VERSION_MISMATCH)), LobbyActions(),
)

/** Échec du salon en toast ; terminé, [onDismiss] efface l'erreur de l'état. */
@Composable
private fun LobbyErrorToast(error: LobbyError?, onDismiss: () -> Unit) {
    if (error == null) return
    val toaster = LocalToaster.current
    // Le refus faute de billets dit combien il en faut
    val text = if (error == LobbyError.Online(OnlineError.NOT_ENOUGH_BILLETS)) {
        stringResource(messageOf(error), ClapStakes.BASE)
    } else {
        stringResource(messageOf(error))
    }
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(error) { toaster.show(Toast(text, ToastKind.ERROR, onDismiss = { dismiss() })) }
}
