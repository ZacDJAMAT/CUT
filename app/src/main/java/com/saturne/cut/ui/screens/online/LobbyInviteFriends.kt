package com.saturne.cut.ui.screens.online

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.components.social.PlayerRowCard
import com.saturne.cut.ui.components.social.SocialOutlineButton

/**
 * Attente de l'invité : les amis à inviter dans le salon, « Inviter » puis « Invité » tant que l'invitation vit. Rien
 * hors de cette étape, ni sans ami (build sans Firebase, invité, aucun ami) : l'écran reste alors celui d'avant.
 */
@Composable
internal fun LobbyInviteFriends(state: OnlineLobbyUiState, actions: LobbyActions, modifier: Modifier = Modifier) {
    if (state.step !is LobbyStep.Hosting || state.friends.isEmpty()) return
    state.inviteNotice?.let { InviteNoticeCard(it, actions.onDismissInviteNotice) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SheetTitle(stringResource(R.string.online_invite_friends_title), SheetColors.Accent)
        state.friends.forEach { InvitableRow(it, enabled = !state.inviteCooldown, actions.onInviteFriend) }
    }
}

/** Un ami : son pseudo, puis « Inviter » (cible de 44 dp au moins) ou l'état « Invité ». [enabled] : faux pendant la pause anti-spam. */
@Composable
private fun InvitableRow(friend: InvitableFriend, enabled: Boolean, onInvite: (String) -> Unit) {
    PlayerRowCard(friend.name) {
        if (friend.sent) {
            val sentLabel = stringResource(R.string.online_invite_sent_description, friend.name)
            Row(
                Modifier.padding(end = 10.dp).semantics { contentDescription = sentLabel },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = BattleColors.ValidDrop)
                Text(stringResource(R.string.online_invite_sent), color = BattleColors.ValidDrop, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            val inviteLabel = stringResource(R.string.online_invite_send_description, friend.name)
            SocialOutlineButton(
                stringResource(R.string.online_invite_send), { onInvite(friend.uid) },
                Modifier.padding(end = 4.dp).semantics { contentDescription = inviteLabel }, enabled = enabled,
            )
        }
    }
}

@Preview(widthDp = 360, name = "Inviter des amis")
@Composable
private fun LobbyInviteFriendsPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LobbyInviteFriends(
            OnlineLobbyUiState(
                access = LobbyAccess.READY, step = LobbyStep.Hosting("ABC234"),
                friends = listOf(InvitableFriend("a", "Margot", sent = true), InvitableFriend("b", "Jean-Baptiste du Cinéma")),
                inviteNotice = InviteNotice.Declined("Lucie"),
            ),
            LobbyActions(),
        )
    }
}

@Preview(widthDp = 360, fontScale = 2f, name = "Inviter des amis : police 200 %")
@Composable
private fun LobbyInviteFriendsLargeFontPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LobbyInviteFriends(
            OnlineLobbyUiState(
                access = LobbyAccess.READY, step = LobbyStep.Hosting("ABC234"),
                friends = listOf(InvitableFriend("a", "Margot"), InvitableFriend("b", "Jean-Baptiste du Cinéma", sent = true)),
            ),
            LobbyActions(),
        )
    }
}
