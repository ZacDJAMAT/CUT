package com.saturne.cut.ui.screens.online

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.social.PlayerAvatar
import com.saturne.cut.ui.components.toast.LocalToaster
import com.saturne.cut.ui.components.toast.Toast
import com.saturne.cut.ui.components.toast.ToastKind
import com.saturne.cut.ui.components.social.SocialOutlineButton
import com.saturne.cut.ui.screens.profile.components.showcaseStage


private val InviteSpacing = 10.dp

/**
 * Accueil du salon : invitations reçues d'amis, « Rejoindre » (même chemin que la saisie du code) ou « Refuser ». Deck pas
 * prêt : « Rejoindre » est désactivé et le message le dit. Rien sans invitation (build sans Firebase, invité, aucune
 * invitation vivante), ni tant que les droits ne sont pas lus.
 */
@Composable
internal fun LobbyInvitesSection(state: OnlineLobbyUiState, actions: LobbyActions, modifier: Modifier = Modifier) {
    val canJoin = state.access == LobbyAccess.READY
    if (state.access != LobbyAccess.READY && state.access != LobbyAccess.DECK_NOT_READY) return
    InviteNoticeToast(state.inviteNotice, actions.onDismissInviteNotice)
    if (state.invites.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(InviteSpacing)) {
        if (!canJoin) SheetBody(stringResource(R.string.online_invite_deck_not_ready), fontSize = 14.sp, align = TextAlign.Start)
        state.invites.forEach { InviteCard(it, canJoin, actions) }
    }
}

/** Une invitation sur sa scène dorée : qui invite, puis « Rejoindre » et « Refuser » de même largeur (à 200 %, les libellés passent à la ligne). */
@Composable
private fun InviteCard(invite: GameInvite, canJoin: Boolean, actions: LobbyActions) {
    val joinLabel = stringResource(R.string.online_invite_join_description, invite.fromName)
    val declineLabel = stringResource(R.string.online_invite_decline_description, invite.fromName)
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().showcaseStage().border(1.dp, SheetColors.Gold.copy(alpha = 0.6f), shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PlayerAvatar(invite.fromName)
            Text(
                stringResource(R.string.online_invite_from, invite.fromName), color = SheetColors.OnDark, fontSize = 16.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            SheetPrimaryButton(
                stringResource(R.string.online_invite_join), { actions.onAcceptInvite(invite) },
                Modifier.weight(1f).semantics { contentDescription = joinLabel }, enabled = canJoin,
            )
            SocialOutlineButton(
                stringResource(R.string.online_invite_decline), { actions.onDeclineInvite(invite) },
                Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = declineLabel },
            )
        }
    }
}

/** Retour d'une invitation en toast : échec ou information ; terminé, [onDismiss] efface le message de l'état. */
@Composable
internal fun InviteNoticeToast(notice: InviteNotice?, onDismiss: () -> Unit) {
    if (notice == null) return
    val toaster = LocalToaster.current
    val text = noticeText(notice)
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(notice) {
        toaster.show(Toast(text, if (notice is InviteNotice.Failed) ToastKind.ERROR else ToastKind.INFO, onDismiss = { dismiss() }))
    }
}

@Composable
private fun noticeText(notice: InviteNotice): String = when (notice) {
    is InviteNotice.Sent -> stringResource(R.string.online_invite_notice_sent, notice.name)
    is InviteNotice.Declined -> stringResource(R.string.online_invite_notice_declined, notice.name)
    is InviteNotice.Failed -> stringResource(inviteErrorMessage(notice.error))
}

private fun inviteErrorMessage(error: SocialError): Int = when (error) {
    SocialError.TOO_SOON -> R.string.online_invite_error_too_soon
    SocialError.NOT_FRIENDS -> R.string.online_invite_error_not_friends
    SocialError.LOBBY_CLOSED -> R.string.online_invite_error_lobby_closed
    SocialError.NETWORK -> R.string.online_error_network
    SocialError.NOT_SIGNED_IN -> R.string.online_error_not_signed_in
    SocialError.CODE_UNKNOWN, SocialError.OWN_CODE, SocialError.ALREADY_FRIENDS, SocialError.ALREADY_SENT,
    SocialError.DENIED -> R.string.online_invite_error_other
}

private val PreviewInvites = listOf(
    GameInvite("a", "Margot", "ABC234", createdAtMillis = 1L),
    GameInvite("b", "Jean-Baptiste du Cinéma", "XK7P9Q", createdAtMillis = 1L),
)

@Preview(widthDp = 360, name = "Invitations reçues")
@Composable
private fun LobbyInvitesPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LobbyInvitesSection(OnlineLobbyUiState(access = LobbyAccess.READY, invites = PreviewInvites), LobbyActions())
    }
}

@Preview(widthDp = 360, fontScale = 2f, name = "Invitations reçues : deck pas prêt, police 200 %")
@Composable
private fun LobbyInvitesDeckNotReadyPreview() = BattlePreviewSurface {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        LobbyInvitesSection(
            OnlineLobbyUiState(
                access = LobbyAccess.DECK_NOT_READY, invites = PreviewInvites,
                inviteNotice = InviteNotice.Failed(SocialError.NETWORK),
            ),
            LobbyActions(),
        )
    }
}
