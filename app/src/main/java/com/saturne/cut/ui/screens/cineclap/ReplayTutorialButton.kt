package com.saturne.cut.ui.screens.cineclap

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors

/** « Revoir le tutoriel », posé dans le coin haut droit de la page Bataille (cible de 48 dp, celle d'IconButton). */
@Composable
internal fun ReplayTutorialButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            Icons.AutoMirrored.Outlined.HelpOutline,
            contentDescription = stringResource(R.string.tuto_replay),
            tint = BattleColors.OnDark,
        )
    }
}
