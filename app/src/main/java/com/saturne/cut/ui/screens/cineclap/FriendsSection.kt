package com.saturne.cut.ui.screens.cineclap

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.social.PlayerAvatar
import com.saturne.cut.ui.screens.battle.menu.FriendsTint
import com.saturne.cut.ui.screens.battle.menu.HomeButton
import com.saturne.cut.ui.screens.battle.menu.ModeCard
import com.saturne.cut.ui.screens.friends.FriendsAccess
import com.saturne.cut.ui.screens.friends.FriendsLists
import com.saturne.cut.ui.screens.friends.FriendsUiState
import com.saturne.cut.ui.screens.friends.friendsViewModel
import com.saturne.cut.ui.screens.online.CodeSheet
import com.saturne.cut.ui.screens.online.LobbyAccess
import com.saturne.cut.ui.screens.online.LobbyActions
import com.saturne.cut.ui.screens.online.InviteNoticeToast
import com.saturne.cut.ui.screens.online.OnlineLobbyUiState
import com.saturne.cut.ui.screens.online.ResumeCard
import com.saturne.cut.ui.screens.online.onlineLobbyViewModel

/**
 * « Contre un ami » sur la page Bataille : le match à reprendre, puis mes amis (touche-en un, « Défier »),
 * « Créer un salon » et « Entrer un code ». Tout part d'ici sans ouvrir de page : la salle d'attente, elle, s'ouvre par
 * [onOpenOnline] (true : sur « Mes amis », pour « Ajouter »). Même ViewModel de salon et même ViewModel d'amis que le reste
 * de l'app. Rien sans compte connecté.
 */
@Composable
internal fun FriendsSection(onOpenOnline: (startOnFriends: Boolean) -> Unit, onDeckMissing: () -> Unit) {
    val lobbyViewModel = onlineLobbyViewModel()
    val friendsViewModel = friendsViewModel()
    val lobby by lobbyViewModel.uiState.collectAsState()
    val friends by friendsViewModel.uiState.collectAsState()
    // La salle d'attente reprend l'écoute des amis du salon : elle ne doit pas être coupée par cette page qui s'efface
    val entering = remember { BooleanArray(1) }
    DisposableEffect(lobbyViewModel) {
        lobbyViewModel.onOpen()
        onDispose { if (!entering[0]) lobbyViewModel.onHidden() }
    }
    DisposableEffect(friendsViewModel) {
        friendsViewModel.onOpen()
        onDispose(friendsViewModel::onClose)
    }
    val openOnline by rememberUpdatedState(onOpenOnline)
    val open = { startOnFriends: Boolean -> entering[0] = true; openOnline(startOnFriends) }
    val actions = remember(lobbyViewModel) {
        LobbyActions(
            onCodeChange = lobbyViewModel::onCodeChange,
            onJoin = { lobbyViewModel.onJoin(); open(false) },
            onResume = { lobbyViewModel.onResumeMatch(); open(false) },
            onDiscard = lobbyViewModel::onDiscardSaved,
            onDismissInviteNotice = lobbyViewModel::onDismissInviteNotice,
            onCreate = { lobbyViewModel.onCreateLobby(); open(false) },
            // Le salon ne s'ouvre que si le défi part (ami pas déjà en partie)
            onChallenge = { lobbyViewModel.onChallenge(it) { open(false) } },
        )
    }
    // Vérification en cours : la carte tient déjà sa place, pour que les autres ne descendent pas d'un coup quand elle apparaît
    if (lobby.access == LobbyAccess.CHECKING || friends.access == FriendsAccess.CHECKING) {
        ModeCard(title = stringResource(R.string.home_friends_title), icon = Icons.Filled.Group, tint = FriendsTint) {
            Text(stringResource(R.string.home_friends_loading), color = BattleColors.OnDarkMuted, fontSize = 14.sp, modifier = Modifier.heightIn(min = LOADING_BODY_HEIGHT))
        }
        return
    }
    val usable = lobby.access == LobbyAccess.READY || lobby.access == LobbyAccess.DECK_NOT_READY
    if (!usable || friends.access != FriendsAccess.READY) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        lobby.resumable?.let { ResumeCard(it, lobby.resumeStaked, lobby.resumeLocked, actions) }
        InviteNoticeToast(lobby.inviteNotice, actions.onDismissInviteNotice)
        FriendsCard(lobby, friends, actions, onAdd = { open(true) }, onDeckMissing = onDeckMissing)
    }
}

@Composable
private fun FriendsCard(lobby: OnlineLobbyUiState, friends: FriendsUiState, actions: LobbyActions, onAdd: () -> Unit, onDeckMissing: () -> Unit) {
    // Les boutons restent actifs : sans deck valide, ils ouvrent la fenêtre « Aucun deck valide » au lieu d'agir
    val ready = lobby.access == LobbyAccess.READY
    fun whenReady(action: () -> Unit) = if (ready) action else onDeckMissing
    var selectedUid by rememberSaveable { mutableStateOf<String?>(null) }
    var codeOpen by rememberSaveable { mutableStateOf(false) }
    val selected = friends.friends.firstOrNull { it.uid == selectedUid } ?: friends.friends.firstOrNull()
    ModeCard(title = stringResource(R.string.home_friends_title), icon = Icons.Filled.Group, tint = FriendsTint) {
        when {
            friends.lists == FriendsLists.LOADING -> Text(stringResource(R.string.home_friends_loading), color = BattleColors.OnDarkMuted, fontSize = 14.sp)
            else -> {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    friends.friends.forEach { friend ->
                        FriendChip(friend, online = friends.statusOf(friend.uid).online, selected = friend.uid == selected?.uid) { selectedUid = friend.uid }
                    }
                    AddChip(onAdd)
                }
                if (selected == null) {
                    Text(stringResource(R.string.home_friends_empty), color = BattleColors.OnDarkMuted, fontSize = 14.sp)
                } else {
                    val description = stringResource(R.string.home_friends_challenge_description, selected.name)
                    HomeButton(
                        stringResource(R.string.home_friends_challenge, selected.name), whenReady { actions.onChallenge(selected.uid) },
                        Modifier.semantics { contentDescription = description },
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    TextLink(stringResource(R.string.online_lobby_create), whenReady(actions.onCreate), Modifier.weight(1f))
                    TextLink(stringResource(R.string.online_hub_enter_code), whenReady { codeOpen = true }, Modifier.weight(1f))
                }
            }
        }
    }
    if (codeOpen) CodeSheet(lobby, actions, onDismiss = { codeOpen = false })
}

/** Un ami : son avatar (point vert s'il est en ligne, anneau doré s'il est retenu) et son pseudo sur une ligne. */
@Composable
private fun FriendChip(friend: Friend, online: Boolean, selected: Boolean, onClick: () -> Unit) {
    val spoken = if (online) stringResource(R.string.friend_online_description, friend.name) else friend.name
    Column(
        // Largeur libre au-delà du minimum : un pseudo de 20 caractères tient en entier, la rangée défile
        Modifier.widthIn(min = CHIP_WIDTH).clickable(role = Role.RadioButton, onClick = onClick).semantics(mergeDescendants = true) {
            contentDescription = spoken
            this.selected = selected
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(AVATAR_RING), contentAlignment = Alignment.Center) {
            // L'anneau est dessiné avant l'avatar : le point de présence passe par-dessus
            if (selected) Box(Modifier.matchParentSize().border(2.dp, BattleColors.Gold, CircleShape))
            PlayerAvatar(friend.name, online = online, size = AVATAR_RING - 8.dp)
        }
        Text(friend.name, color = BattleColors.OnDark, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** « Ajouter » : un rond en pointillés qui ouvre « Mes amis ». */
@Composable
private fun AddChip(onClick: () -> Unit) {
    val label = stringResource(R.string.home_friends_add)
    val description = stringResource(R.string.home_friends_add_description)
    Column(
        Modifier.width(CHIP_WIDTH).clickable(role = Role.Button, onClickLabel = description, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(AVATAR_RING).padding(4.dp).drawBehind {
                drawCircle(
                    BattleColors.OnDarkMuted,
                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
                )
            },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Add, contentDescription = null, tint = BattleColors.OnDark) }
        Text(label, color = BattleColors.OnDark, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
    }
}

private val CHIP_WIDTH = 68.dp
private val AVATAR_RING = 58.dp

/** Hauteur approchée du contenu de la carte une fois chargée (amis, « Défier », liens). */
private val LOADING_BODY_HEIGHT = 214.dp
