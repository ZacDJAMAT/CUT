package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.ClapBadge
import com.saturne.cut.ui.components.battle.PlayerBanner
import com.saturne.cut.ui.components.battle.actLabel

/** Barre du haut : bannière du joueur, clap au centre et bannière adverse. */
@Composable
internal fun BattleTopBar(
    state: BattleTestUiState,
    tight: Boolean,
    onClapPositioned: (Offset) -> Unit,
    onClapClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (tight) BattleLayout.topBarTightHeight else BattleLayout.topBarHeight)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerBanner(state.playerName, isMine = true)

        // Centre : libellé de l'acte au-dessus du clap, pour toujours savoir où l'on en est
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                actLabel(state.act),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = 2.dp),
            )
            // Centre : Clap de cinéma 3D stylisé ("Clap!")
            ClapBadge(
                size = if (tight) 40.dp else 46.dp,
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .onGloballyPositioned { onClapPositioned(it.boundsInRoot().center) },
                onClick = onClapClick,
            )
        }

        PlayerBanner(state.opponentName, isMine = false)
    }
}
