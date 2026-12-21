package com.saturne.cut.ui.screens.friends.components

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
import com.saturne.cut.ui.screens.friends.FriendsNotice



/**
 * Retour de la dernière action en toast : erreur ou confirmation. Seule une erreur réseau propose « Réessayer ». Le toast
 * terminé (temps ou geste), [onDismiss] efface le message de l'état.
 */
@Composable
internal fun FriendsNoticeToast(notice: FriendsNotice?, onRetry: () -> Unit, onDismiss: () -> Unit) {
    if (notice == null) return
    val toaster = LocalToaster.current
    val error = notice as? FriendsNotice.Error
    val text = noticeText(notice)
    val retryLabel = stringResource(R.string.action_retry)
    val retry by rememberUpdatedState(onRetry)
    val dismiss by rememberUpdatedState(onDismiss)
    LaunchedEffect(notice) {
        val canRetry = error?.error == SocialError.NETWORK
        toaster.show(
            Toast(
                text, if (error != null) ToastKind.ERROR else ToastKind.SUCCESS,
                actionLabel = retryLabel.takeIf { canRetry }, onAction = { retry() }.takeIf { canRetry }, onDismiss = { dismiss() },
            ),
        )
    }
}

@Composable
private fun noticeText(notice: FriendsNotice): String = when (notice) {
    FriendsNotice.RequestSent -> stringResource(R.string.friends_notice_sent)
    FriendsNotice.RequestCancelled -> stringResource(R.string.friends_notice_cancelled)
    is FriendsNotice.Accepted -> stringResource(R.string.friends_notice_accepted, notice.name)
    FriendsNotice.LimitReached -> stringResource(R.string.friends_notice_limit)
    is FriendsNotice.Error -> stringResource(friendsErrorMessage(notice.error))
}

/** Message d'une erreur de l'écran Amis (dans ce message, ou sous le champ du code). */
internal fun friendsErrorMessage(error: SocialError): Int = when (error) {
    SocialError.CODE_UNKNOWN -> R.string.friends_error_code_unknown
    SocialError.OWN_CODE -> R.string.friends_error_own_code
    SocialError.ALREADY_FRIENDS -> R.string.friends_error_already_friends
    SocialError.ALREADY_SENT -> R.string.friends_error_already_sent
    SocialError.TOO_SOON -> R.string.friends_error_too_soon
    SocialError.NOT_SIGNED_IN -> R.string.friends_error_not_signed_in
    SocialError.NOT_FRIENDS -> R.string.friends_error_not_friends
    SocialError.NETWORK -> R.string.friends_error_network
    SocialError.DENIED -> R.string.friends_error_denied
    SocialError.LOBBY_CLOSED, SocialError.FRIEND_BUSY -> R.string.friends_error_other
}
