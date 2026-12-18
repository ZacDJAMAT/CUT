package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetSoft

private val ROW_MIN_HEIGHT = 56.dp
private val ROW_PADDING = 16.dp
private val BADGE_MIN_SIZE = 24.dp

/**
 * Ligne « Amis » du profil, sur la scène de la vitrine : ouvre l'écran Amis. [requests] : demandes reçues en attente,
 * montrées par une pastille et annoncées dans la description de la ligne (rien à 0).
 */
@Composable
fun FriendsRow(requests: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.profile_friends)
    val description = if (requests > 0) {
        "$title, ${pluralStringResource(R.plurals.profile_friends_requests, requests, requests)}"
    } else {
        title
    }
    Row(
        modifier
            .fillMaxWidth()
            .showcaseStage()
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.profile_friends_open), onClick = onOpen)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = ROW_PADDING),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title, color = SheetColors.OnDark, fontSize = 16.sp, fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
        )
        if (requests > 0) {
            Text(
                requests.toString(), color = BattleColors.Ink, fontSize = 13.sp, fontWeight = FontWeight.Black,
                modifier = Modifier
                    .background(SheetColors.Gold, CircleShape)
                    .heightIn(min = BADGE_MIN_SIZE)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = SheetSoft)
    }
}
