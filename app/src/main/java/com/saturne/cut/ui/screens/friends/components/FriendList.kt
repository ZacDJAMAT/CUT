package com.saturne.cut.ui.screens.friends.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.domain.social.Friend
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetLinkButton
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.profile.components.showcaseStage

private val SECTION_SPACING = 8.dp
private val ROW_PADDING = 16.dp
private val ROW_SPACING = 4.dp

/** Rubrique de l'écran Amis : titre doré, puis ses lignes sur la scène du profil. */
@Composable
internal fun FriendsSection(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(SECTION_SPACING)) {
        SheetTitle(title, SheetColors.Accent)
        Column(Modifier.fillMaxWidth().showcaseStage().padding(ROW_PADDING), verticalArrangement = Arrangement.spacedBy(ROW_SPACING)) {
            content()
        }
    }
}

/** Pseudo d'une ligne : à 200 % de police il passe à la ligne, sans déborder. */
@Composable
internal fun FriendName(name: String, modifier: Modifier = Modifier) {
    Text(
        name, color = SheetColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Bold,
        maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = modifier,
    )
}

/** Amis, avec « Retirer » (confirmé ensuite par un dialogue). [pending] : comptes dont une action est en cours. */
@Composable
internal fun FriendList(friends: List<Friend>, pending: Set<String>, onRemove: (Friend) -> Unit, modifier: Modifier = Modifier) {
    FriendsSection(stringResource(R.string.friends_list_title, friends.size), modifier) {
        friends.forEach { friend ->
            val description = stringResource(R.string.friends_remove_description, friend.name)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                FriendName(friend.name, Modifier.weight(1f))
                SheetLinkButton(
                    stringResource(R.string.friends_remove), { onRemove(friend) },
                    Modifier.heightIn(min = 48.dp).semantics { contentDescription = description },
                    enabled = friend.uid !in pending, color = SheetColors.Danger,
                )
            }
        }
    }
}
