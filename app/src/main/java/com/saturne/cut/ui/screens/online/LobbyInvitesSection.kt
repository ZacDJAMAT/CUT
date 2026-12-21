package com.saturne.cut.ui.screens.online

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.components.toast.LocalToaster
import com.saturne.cut.ui.components.toast.Toast
import com.saturne.cut.ui.components.toast.ToastKind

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
    SocialError.FRIEND_BUSY -> R.string.online_invite_error_friend_busy
    SocialError.NETWORK -> R.string.online_error_network
    SocialError.NOT_SIGNED_IN -> R.string.online_error_not_signed_in
    SocialError.CODE_UNKNOWN, SocialError.OWN_CODE, SocialError.ALREADY_FRIENDS, SocialError.ALREADY_SENT,
    SocialError.DENIED -> R.string.online_invite_error_other
}
