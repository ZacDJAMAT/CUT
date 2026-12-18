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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.GameInvite
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant
import com.saturne.cut.ui.components.battle.card.BattlePreviewSurface
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton

/** Hauteur du bouton « Rejoindre » d'une invitation (au-dessus des 48 dp d'une cible tactile). */
private val InviteButtonHeight = 52.dp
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
    state.inviteNotice?.let { InviteNoticeCard(it, actions.onDismissInviteNotice) }
    if (state.invites.isEmpty()) return
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(BattleColors.CinemaPetrolLight, BattleColors.CinemaPetrol)), shape)
            .border(1.5.dp, BattleColors.Gold, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(InviteSpacing),
    ) {
        Text(
            stringResource(R.string.online_invites_title), color = BattleColors.Gold, fontSize = 17.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.semantics { heading() },
        )
        if (!canJoin) SheetBody(stringResource(R.string.online_invite_deck_not_ready), fontSize = 14.sp, align = TextAlign.Start)
        state.invites.forEach { InviteRow(it, canJoin, actions) }
    }
}

/** Une invitation : qui invite, puis « Rejoindre » et « Refuser » de même largeur (à 200 %, les libellés passent à la ligne). */
@Composable
private fun InviteRow(invite: GameInvite, canJoin: Boolean, actions: LobbyActions) {
    val joinLabel = stringResource(R.string.online_invite_join_description, invite.fromName)
    val declineLabel = stringResource(R.string.online_invite_decline_description, invite.fromName)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            stringResource(R.string.online_invite_from, invite.fromName), color = BattleColors.OnDark, fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SlantedButton(
                stringResource(R.string.online_invite_join), { actions.onAcceptInvite(invite) }, SlantedVariant.ACTION,
                Modifier.weight(1f).heightIn(min = InviteButtonHeight).semantics { contentDescription = joinLabel },
                leaning = false, enabled = canJoin,
            )
            SheetLinkButton(
                stringResource(R.string.online_invite_decline), { actions.onDeclineInvite(invite) },
                Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = declineLabel },
            )
        }
    }
}

/** Retour d'une invitation : échec (liseré rouge, annoncé tout de suite) ou information (annoncée poliment). */
@Composable
internal fun InviteNoticeCard(notice: InviteNotice, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val failed = notice is InviteNotice.Failed
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier
            .fillMaxWidth()
            .background(BattleColors.Ink.copy(alpha = 0.9f), shape)
            .border(1.dp, if (failed) SheetColors.Error else SheetColors.Outline, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { liveRegion = if (failed) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(noticeText(notice), color = BattleColors.OnDark, fontSize = 15.sp, textAlign = TextAlign.Center)
        SheetLinkButton(stringResource(R.string.online_lobby_dismiss), onDismiss, Modifier.heightIn(min = 48.dp), color = BattleColors.Gold)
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
