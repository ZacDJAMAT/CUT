package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.saturne.cut.ui.components.battle.board.ClapBadge
import com.saturne.cut.ui.components.battle.FitText
import com.saturne.cut.ui.components.battle.board.PlayerBanner
import com.saturne.cut.ui.components.battle.actLabel

/** Emplacement central fixe : le clap et l'acte y sont centrés sur l'écran, les bandeaux se partagent le reste à égalité. */
private val CENTER_SLOT_WIDTH = 120.dp

/** Taille du libellé d'acte : la plus grande qui tient dans l'emplacement central, sans descendre sous [ACT_LABEL_MIN_DP]. */
private const val ACT_LABEL_MAX_DP = 12f
private const val ACT_LABEL_TIGHT_MAX_DP = 10f
private const val ACT_LABEL_MIN_DP = 7f

/** Hauteur des bandeaux joueurs, sous la hauteur de la barre pour laisser de la marge au-dessus et en dessous. */
private val BANNER_HEIGHT = 40.dp
private val BANNER_TIGHT_HEIGHT = 32.dp

/** Barre du haut : bannière du joueur, clap au centre exact de l'écran et bannière adverse. */
@Composable
internal fun BattleTopBar(
    state: BattleTestUiState,
    tight: Boolean,
    onClapPositioned: (Offset) -> Unit,
    onClapClick: () -> Unit,
) {
    val bannerHeight = if (tight) BANNER_TIGHT_HEIGHT else BANNER_HEIGHT
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (tight) BattleLayout.topBarTightHeight else BattleLayout.topBarHeight)
            .padding(horizontal = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Deux bandeaux au même poids : l'emplacement central est exactement au milieu de la barre
        PlayerBanner(state.playerName, isMine = true, modifier = Modifier.weight(1f).height(bannerHeight))

        // Centre : libellé de l'acte au-dessus du clap, pour toujours savoir où l'on en est
        Column(Modifier.width(CENTER_SLOT_WIDTH), horizontalAlignment = Alignment.CenterHorizontally) {
            // Le libellé grandit jusqu'à la largeur de l'emplacement puis rétrécit pour rester entier
            FitText(
                actLabel(state.act),
                color = Color.White,
                maxDp = if (tight) ACT_LABEL_TIGHT_MAX_DP else ACT_LABEL_MAX_DP,
                minDp = ACT_LABEL_MIN_DP,
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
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

        PlayerBanner(state.opponentName, isMine = false, modifier = Modifier.weight(1f).height(bannerHeight))
    }
}
