package com.saturne.cut.ui.screens.friends.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.components.social.SocialNoticeCard
import com.saturne.cut.ui.screens.friends.FriendsNotice



/**
 * Retour de la dernière action : erreur (liseré rouge, annoncée tout de suite) ou confirmation (annoncée poliment).
 * Seule une erreur réseau propose « Réessayer ».
 */
@Composable
internal fun FriendsNoticeCard(notice: FriendsNotice, onRetry: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val error = notice as? FriendsNotice.Error
    SocialNoticeCard(
        noticeText(notice), isError = error != null, onDismiss = onDismiss, modifier = modifier,
        onRetry = onRetry.takeIf { error?.error == SocialError.NETWORK },
    )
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
    SocialError.LOBBY_CLOSED -> R.string.friends_error_other
}
