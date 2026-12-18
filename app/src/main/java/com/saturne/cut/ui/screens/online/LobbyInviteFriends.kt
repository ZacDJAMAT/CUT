package com.saturne.cut.ui.screens.online

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetLinkButton

/**
 * Attente de l'invité : les amis à inviter dans le salon, « Inviter » puis « Invité » tant que l'invitation vit. Rien
 * hors de cette étape, ni sans ami (build sans Firebase, invité, aucun ami) : l'écran reste alors celui d'avant.
 */
@Composable
internal fun LobbyInviteFriends(state: OnlineLobbyUiState, actions: LobbyActions, modifier: Modifier = Modifier) {
    if (state.step !is LobbyStep.Hosting || state.friends.isEmpty()) return
    state.inviteNotice?.let { InviteNoticeCard(it, actions.onDismissInviteNotice) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .background(BattleColors.Ink.copy(alpha = 0.6f), shape)
            .border(1.dp, BattleColors.Gold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            stringResource(R.string.online_invite_friends_title), color = BattleColors.Gold, fontSize = 17.sp,
            fontWeight = FontWeight.Black, modifier = Modifier.padding(bottom = 4.dp).semantics { heading() },
        )
        state.friends.forEach { FriendRow(it, enabled = !state.inviteCooldown, actions.onInviteFriend) }
    }
}

/**
 * Un ami : son pseudo, puis « Inviter » (cible de 48 dp) ou l'état « Invité ». [enabled] : faux pendant la pause
 * anti-spam qui suit un envoi.
 */
@Composable
private fun FriendRow(friend: InvitableFriend, enabled: Boolean, onInvite: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            friend.name, color = BattleColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (friend.sent) {
            val sentLabel = stringResource(R.string.online_invite_sent_description, friend.name)
            Text(
                stringResource(R.string.online_invite_sent), color = BattleColors.OnDarkMuted, fontSize = 15.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.semantics { contentDescription = sentLabel },
            )
        } else {
            val inviteLabel = stringResource(R.string.online_invite_send_description, friend.name)
            SheetLinkButton(
                stringResource(R.string.online_invite_send), { onInvite(friend.uid) },
                Modifier.heightIn(min = 48.dp).semantics { contentDescription = inviteLabel }, enabled = enabled, color = BattleColors.Gold,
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
