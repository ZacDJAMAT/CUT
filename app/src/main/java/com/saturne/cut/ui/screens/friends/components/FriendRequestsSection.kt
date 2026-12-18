package com.saturne.cut.ui.screens.friends.components

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.social.PlayerRowCard
import com.saturne.cut.ui.components.social.SocialOutlineButton

/** Demandes reçues : « Accepter », ou la croix pour refuser (le refus est silencieux : l'expéditeur n'en sait rien). */
@Composable
internal fun IncomingRequests(
    requests: List<FriendRequest>,
    pending: Set<String>,
    onAccept: (FriendRequest) -> Unit,
    onDecline: (FriendRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    FriendsSection(stringResource(R.string.friends_incoming_title, requests.size), modifier) {
        requests.forEach { request ->
            val enabled = request.fromUid !in pending
            val acceptLabel = stringResource(R.string.friends_accept_description, request.fromName)
            val declineLabel = stringResource(R.string.friends_decline_description, request.fromName)
            PlayerRowCard(request.fromName) {
                SocialOutlineButton(
                    stringResource(R.string.friends_accept), { onAccept(request) },
                    Modifier.semantics { contentDescription = acceptLabel }, enabled = enabled,
                )
                IconButton({ onDecline(request) }, Modifier.size(48.dp), enabled = enabled) {
                    Icon(Icons.Filled.Close, contentDescription = declineLabel, tint = BattleColors.OnDarkMuted)
                }
            }
        }
    }
}

/**
 * Demandes envoyées, sans réponse visible : un refus ne se voit jamais ([FriendRequest.declined] est ignoré ici). Le
 * pseudo du destinataire n'est pas connu : les demandes sont numérotées dans l'ordre d'envoi (date du serveur), pour
 * qu'un numéro ne change pas d'une lecture à l'autre.
 */
@Composable
internal fun OutgoingRequests(
    requests: List<FriendRequest>,
    pending: Set<String>,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ordered = remember(requests) {
        requests.sortedWith(compareBy(nullsLast()) { request: FriendRequest -> request.createdAtMillis }.thenBy { it.toUid })
    }
    FriendsSection(stringResource(R.string.friends_outgoing_title, ordered.size), modifier) {
        ordered.forEachIndexed { index, request ->
            val number = index + 1
            val cancelLabel = stringResource(R.string.friends_cancel_description, number)
            PlayerRowCard(stringResource(R.string.friends_outgoing_item, number)) {
                SocialOutlineButton(
                    stringResource(R.string.friends_cancel), { onCancel(request.toUid) },
                    Modifier.semantics { contentDescription = cancelLabel }, enabled = request.toUid !in pending, color = SheetColors.Danger,
                )
            }
        }
    }
}
