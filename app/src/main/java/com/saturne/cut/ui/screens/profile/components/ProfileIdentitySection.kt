package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.MythTitleBrush
import com.saturne.cut.ui.components.sheet.SheetLabelValue
import com.saturne.cut.ui.components.sheet.SheetSoft
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.screens.profile.ProfileIdentity
import com.saturne.cut.ui.screens.profile.ProfileLabels

private val AVATAR_SIZE = 88.dp
private val AVATAR_BORDER_WIDTH = 2.dp
private val AVATAR_INITIAL_SIZE = 40.sp
private val EDIT_ICON_SIZE = 18.dp
private val INFO_SPACING = 12.dp

/** Identité du compte : avatar à l'initiale, pseudo modifiable, e-mail, méthode de connexion, rôle et date d'inscription. */
@Composable
fun ProfileIdentitySection(
    identity: ProfileIdentity,
    onEditName: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(identity.avatarInitial)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(identity.displayName, style = SheetText.HeaderName, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // Le profil distant pas encore lu, le pseudo affiché n'est qu'une proposition : rien à modifier
            if (identity.profileLoaded) {
                IconButton(onClick = onEditName, enabled = enabled) {
                    Icon(Icons.Filled.Edit, contentDescription = "Modifier le pseudo", tint = SheetSoft, modifier = Modifier.size(EDIT_ICON_SIZE))
                }
            }
        }
        Text(identity.roleLabel.uppercase(), style = SheetText.HeaderLabel)
        Column(
            Modifier.fillMaxWidth().padding(top = INFO_SPACING),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(INFO_SPACING),
        ) {
            SheetLabelValue("E-mail", identity.email)
            SheetLabelValue("Connexion", ProfileLabels.authMethod(identity.authMethod))
            identity.memberSince?.let { SheetLabelValue("Membre depuis le", it) }
        }
    }
}

/** Avatar rond à l'initiale du pseudo, cerclé d'or comme les titres de la fiche. */
@Composable
private fun Avatar(initial: String) {
    Box(
        Modifier
            .size(AVATAR_SIZE)
            .background(BattleColors.Panel, CircleShape)
            .border(AVATAR_BORDER_WIDTH, MythTitleBrush, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(initial, style = TextStyle(brush = MythTitleBrush, fontSize = AVATAR_INITIAL_SIZE, fontWeight = FontWeight.Black))
    }
}
