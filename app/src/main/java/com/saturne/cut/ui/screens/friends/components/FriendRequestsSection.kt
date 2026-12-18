package com.saturne.cut.ui.screens.friends.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.FriendCodeRules
import com.saturne.cut.domain.social.FriendRequest
import com.saturne.cut.ui.components.sheet.SheetBody
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetPrimaryButton
import com.saturne.cut.ui.components.sheet.SheetSoft

private val BUTTON_SPACING = 8.dp

/** Demandes reçues : « Accepter » ou « Refuser » (le refus est silencieux : l'expéditeur n'en sait rien). */
@Composable
internal fun IncomingRequests(
    requests: List<FriendRequest>,
    pending: Set<String>,
    onAccept: (FriendRequest) -> Unit,
    onDecline: (FriendRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    FriendsSection(stringResource(R.string.friends_incoming_title), modifier) {
        requests.forEach { request ->
            val busy = request.fromUid in pending
            val acceptLabel = stringResource(R.string.friends_accept_description, request.fromName)
            val declineLabel = stringResource(R.string.friends_decline_description, request.fromName)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(BUTTON_SPACING)) {
                FriendName(request.fromName)
                // Deux boutons de même largeur : à 200 % de police, leurs libellés passent à la ligne sans déborder
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BUTTON_SPACING), verticalAlignment = Alignment.CenterVertically) {
                    SheetPrimaryButton(
                        stringResource(R.string.friends_accept), { onAccept(request) },
                        Modifier.weight(1f).semantics { contentDescription = acceptLabel }, enabled = !busy, busy = busy,
                    )
                    SheetLinkButton(
                        stringResource(R.string.friends_decline), { onDecline(request) },
                        Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = declineLabel }, enabled = !busy,
                    )
                }
            }
        }
    }
}

/**
 * Demandes envoyées, « En attente de réponse » tant que l'autre ne répond pas : un refus ne se voit jamais
 * ([FriendRequest.declined] est ignoré ici). Le pseudo du destinataire n'est pas connu : les demandes sont numérotées
 * dans l'ordre d'envoi (date du serveur), pour qu'un numéro ne change pas d'une lecture à l'autre.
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
    FriendsSection(stringResource(R.string.friends_outgoing_title), modifier) {
        SheetBody(
            pluralStringResource(R.plurals.friends_outgoing_help, FriendCodeRules.REQUEST_RETENTION_DAYS, FriendCodeRules.REQUEST_RETENTION_DAYS),
            fontSize = 14.sp, align = TextAlign.Start,
        )
        ordered.forEachIndexed { index, request ->
            val number = index + 1
            val cancelLabel = stringResource(R.string.friends_cancel_description, number)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    FriendName(stringResource(R.string.friends_outgoing_item, number))
                    Text(stringResource(R.string.friends_pending), color = SheetSoft, fontSize = 13.sp)
                }
                SheetLinkButton(
                    stringResource(R.string.friends_cancel), { onCancel(request.toUid) },
                    Modifier.heightIn(min = 48.dp).semantics { contentDescription = cancelLabel },
                    enabled = request.toUid !in pending, color = SheetColors.Gold,
                )
            }
        }
    }
}
