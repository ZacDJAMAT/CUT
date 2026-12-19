package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors

private val BUTTON_SIZE = 48.dp
private val BADGE_MIN_SIZE = 20.dp

/**
 * Petit bouton « Amis » dans le coin du profil : ouvre la page « Mes amis ». [requests] : demandes reçues en attente,
 * montrées par une pastille et annoncées dans la description du bouton (rien à 0).
 */
@Composable
fun FriendsCornerButton(requests: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.friends_open_hub)
    val description = if (requests > 0) {
        "$title, ${pluralStringResource(R.plurals.profile_friends_requests, requests, requests)}"
    } else {
        title
    }
    Box(modifier.size(BUTTON_SIZE)) {
        IconButton(onOpen, Modifier.size(BUTTON_SIZE).semantics { contentDescription = description }) {
            Icon(Icons.Filled.Group, contentDescription = null, tint = SheetColors.OnDark)
        }
        if (requests > 0) {
            Text(
                requests.toString(), color = BattleColors.Ink, fontSize = 12.sp, fontWeight = FontWeight.Black,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(SheetColors.Gold, CircleShape)
                    .heightIn(min = BADGE_MIN_SIZE)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}
