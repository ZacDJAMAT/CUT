package com.saturne.cut.ui.screens.friends.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.domain.social.FriendStatus
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.components.social.FriendActionsSheet
import com.saturne.cut.ui.components.social.MoreActionsButton
import com.saturne.cut.ui.components.social.PlayerRowCard
import com.saturne.cut.ui.components.social.SocialOutlineButton

private val SECTION_SPACING = 8.dp
private val ROW_SPACING = 8.dp

/** Rubrique de l'écran Amis : titre doré, puis une ligne par joueur, chacune sur sa scène. */
@Composable
internal fun FriendsSection(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(SECTION_SPACING)) {
        SheetTitle(title, SheetColors.Accent)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ROW_SPACING)) { content() }
    }
}

/**
 * Amis : avatar, pseudo et point vert de présence, « Défier » quand [onChallenge] est donné, puis la feuille de l'ami
 * (bilan de duels, retrait confirmé ensuite par un dialogue). [pending] : comptes dont une action est en cours.
 * Les lignes sont sans sous-titre : seul le pseudo s'affiche.
 */
@Composable
internal fun FriendList(
    friends: List<Friend>,
    statusOf: (String) -> FriendStatus,
    pending: Set<String>,
    onRemove: (Friend) -> Unit,
    modifier: Modifier = Modifier,
    onChallenge: ((Friend) -> Unit)? = null,
    challengeEnabled: Boolean = true,
) {
    var menu by remember { mutableStateOf<Friend?>(null) }
    FriendsSection(stringResource(R.string.friends_list_title, friends.size), modifier) {
        friends.forEach { friend ->
            val status = statusOf(friend.uid)
            val busy = friend.uid in pending
            PlayerRowCard(friend.name, online = status.online) {
                if (onChallenge != null) {
                    val description = stringResource(R.string.friend_challenge_description, friend.name)
                    SocialOutlineButton(
                        stringResource(R.string.friend_challenge), { onChallenge(friend) },
                        Modifier.semantics { contentDescription = description }, enabled = challengeEnabled && !busy,
                    )
                }
                MoreActionsButton(stringResource(R.string.friend_more_description, friend.name), { menu = friend })
            }
        }
    }
    menu?.let { friend ->
        // L'ami retiré entre-temps ne laisse pas une feuille orpheline
        if (friends.none { it.uid == friend.uid }) {
            menu = null
        } else {
            val status = statusOf(friend.uid)
            FriendActionsSheet(
                name = friend.name, online = status.online, record = status.record,
                onRemove = { menu = null; onRemove(friend) }, onDismiss = { menu = null },
            )
        }
    }
}
