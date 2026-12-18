package com.saturne.cut.ui.screens.friends.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.SocialError
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.screens.friends.FriendsNotice

private val NOTICE_CORNER = 14.dp

/**
 * Retour de la dernière action : erreur (liseré rouge, annoncée tout de suite) ou confirmation (annoncée poliment).
 * Seule une erreur réseau propose « Réessayer ».
 */
@Composable
internal fun FriendsNoticeCard(notice: FriendsNotice, onRetry: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val error = notice as? FriendsNotice.Error
    val shape = RoundedCornerShape(NOTICE_CORNER)
    Column(
        modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, if (error != null) SheetColors.Error else SheetColors.Outline), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Seul le message est annoncé, sans les libellés des boutons
        Text(
            noticeText(notice), color = SheetColors.OnDark, fontSize = 15.sp, textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = if (error != null) LiveRegionMode.Assertive else LiveRegionMode.Polite },
        )
        if (error?.error == SocialError.NETWORK) {
            SheetLinkButton(stringResource(R.string.action_retry), onRetry, Modifier.heightIn(min = 48.dp), color = SheetColors.Gold)
        }
        SheetLinkButton(stringResource(R.string.friends_notice_dismiss), onDismiss, Modifier.heightIn(min = 48.dp))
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
    SocialError.LOBBY_CLOSED -> R.string.friends_error_other
}
