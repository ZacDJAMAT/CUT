package com.saturne.cut.ui.screens.online

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.battle.online.OnlineProtocol
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendStatus
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetError
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSpacing
import com.saturne.cut.ui.components.sheet.SheetTextField
import com.saturne.cut.ui.components.social.SocialBusy
import com.saturne.cut.ui.components.social.SocialOutlineButton
import com.saturne.cut.ui.screens.friends.FriendsAccess
import com.saturne.cut.ui.screens.friends.FriendsLists
import com.saturne.cut.ui.screens.friends.FriendsUiState
import com.saturne.cut.ui.screens.friends.components.FriendList

/**
 * Hub « Jouer avec un ami » : les invitations reçues, puis mes amis avec « Défier ». Sans droit de
 * jouer, ce qui l'empêche (comptes, connexion, deck) à la place.
 */
@Composable
internal fun HubContent(state: OnlineLobbyUiState, actions: LobbyActions, friends: FriendsUiState, friendActions: HubFriendActions) {
    when (state.access) {
        LobbyAccess.CHECKING -> SocialBusy(stringResource(R.string.online_lobby_checking))
        LobbyAccess.NO_ACCOUNTS -> SheetBody(stringResource(R.string.online_lobby_no_accounts), fontSize = 16.sp)
        LobbyAccess.NOT_SIGNED_IN -> SheetBody(stringResource(R.string.online_lobby_not_signed_in), fontSize = 16.sp)
        LobbyAccess.READY, LobbyAccess.DECK_NOT_READY -> {
            val ready = state.access == LobbyAccess.READY
            // Match non terminé : le salon le reprend d'office ; après un échec, seul « Réessayer » est proposé
            if (ready && state.resumable != null) {
                SheetPrimaryButton(stringResource(R.string.online_retry), actions.onResume)
                return
            }
            if (!ready) {
                SheetBody(stringResource(R.string.online_lobby_deck_not_ready), fontSize = 16.sp)
                SheetPrimaryButton(stringResource(R.string.online_lobby_edit_deck), actions.onEditDeck)
            }
            InviteNoticeToast(state.inviteNotice, actions.onDismissInviteNotice)
            HubFriends(ready, actions, friends, friendActions)
        }
    }
}

/** Mes amis : une ligne chacun, « Défier » crée un salon et l'y invite. Sans ami, de quoi en ajouter. */
@Composable
private fun HubFriends(canChallenge: Boolean, actions: LobbyActions, friends: FriendsUiState, friendActions: HubFriendActions) {
    if (friends.access != FriendsAccess.READY) return
    when (friends.lists) {
        FriendsLists.LOADING -> SocialBusy(stringResource(R.string.friends_checking))
        FriendsLists.FAILED -> SheetError(stringResource(R.string.friends_lists_failed))
        FriendsLists.READY -> if (friends.friends.isEmpty()) {
            SheetBody(stringResource(R.string.online_hub_empty), fontSize = 15.sp)
            SocialOutlineButton(stringResource(R.string.online_hub_add_friend), friendActions.onOpenFriends, Modifier.heightIn(min = 48.dp))
        } else {
            FriendList(
                friends.friends, friends::statusOf, friends.pending, friendActions.onRemove,
                onChallenge = { actions.onChallenge(it.uid) }, challengeEnabled = canChallenge,
            )
        }
    }
}

/** Bas de l'accueil : pour jouer avec quelqu'un qui n'est pas dans mes amis, créer un salon ou entrer son code. */
@Composable
internal fun HubBottomBar(state: OnlineLobbyUiState, actions: LobbyActions) {
    if (state.access != LobbyAccess.READY && state.access != LobbyAccess.DECK_NOT_READY) return
    val ready = state.access == LobbyAccess.READY
    var codeOpen by remember { mutableStateOf(false) }
    Column(
        Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = SheetSpacing.Horizontal).padding(top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(stringResource(R.string.online_hub_not_a_friend), color = BattleColors.OnDarkMuted, fontSize = 14.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SocialOutlineButton(stringResource(R.string.online_lobby_create), actions.onCreate, Modifier.weight(1f).heightIn(min = 52.dp), enabled = ready)
            SocialOutlineButton(stringResource(R.string.online_hub_enter_code), { codeOpen = true }, Modifier.weight(1f).heightIn(min = 52.dp), enabled = ready)
        }
    }
    if (codeOpen) CodeSheet(state, actions, onDismiss = { codeOpen = false })
}

/** Saisie du code d'un salon : majuscules, clavier sans suggestions, « Rejoindre » depuis le clavier. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CodeSheet(state: OnlineLobbyUiState, actions: LobbyActions, onDismiss: () -> Unit) {
    val join = {
        if (state.codeComplete) {
            onDismiss()
            actions.onJoin()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SheetColors.Background,
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.online_hub_code_title), color = SheetColors.OnDark, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            SheetBody(stringResource(R.string.online_hub_code_hint), fontSize = 14.sp, align = TextAlign.Start)
            SheetTextField(
                state.codeInput, actions.onCodeChange, stringResource(R.string.online_lobby_code_label),
                keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Go, capitalization = KeyboardCapitalization.Characters,
                keyboardActions = KeyboardActions(onGo = { join() }),
                supportingText = pluralStringResource(R.plurals.online_lobby_code_supporting, OnlineProtocol.CODE_LENGTH, OnlineProtocol.CODE_LENGTH),
            )
            SheetPrimaryButton(stringResource(R.string.online_lobby_join), join, enabled = state.codeComplete)
        }
    }
}

private val PreviewFriends = FriendsUiState(
    access = FriendsAccess.READY, lists = FriendsLists.READY,
    friends = listOf(Friend("a", "Margot"), Friend("b", "Jean-Baptiste du Cinéma"), Friend("c", "Lucie")),
    status = mapOf("a" to FriendStatus(online = true)),
)

@Preview(widthDp = 360, heightDp = 700, name = "Hub : amis")
@Composable
private fun HubPreview() = OnlineLobbyContent(OnlineLobbyUiState(access = LobbyAccess.READY), LobbyActions(), friends = PreviewFriends)

@Preview(widthDp = 360, heightDp = 700, fontScale = 2f, name = "Hub : police 200 %")
@Composable
private fun HubLargeFontPreview() = OnlineLobbyContent(OnlineLobbyUiState(access = LobbyAccess.READY), LobbyActions(), friends = PreviewFriends)

@Preview(widthDp = 360, heightDp = 700, name = "Hub : sans ami, deck pas prêt")
@Composable
private fun HubEmptyPreview() = OnlineLobbyContent(
    OnlineLobbyUiState(access = LobbyAccess.DECK_NOT_READY, resumable = "XK7P9Q"), LobbyActions(),
    friends = FriendsUiState(access = FriendsAccess.READY, lists = FriendsLists.READY),
)
