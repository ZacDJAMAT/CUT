package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.online.OnlineBattleUi
import com.saturne.cut.ui.screens.battle.online.OnlineStakeUi

/*
 * Aperçus de l'écran de fin de partie, toujours l'écran de combat entier : victoire et défaite, sans mise (match entre amis)
 * et avec mise (recherche d'adversaire, gain ou perte affiché sous le score avec l'icône de billet).
 * Le panneau s'affiche d'emblée (sans l'annonce qui le précède, sans animation) pour qu'on le voie en aperçu statique.
 * Tailles et styles du panneau : constantes en tête de ui/screens/battle/endgame/EndGamePanel.kt.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

/** Montant de la mise de chaque joueur dans les aperçus, en billets : le gain ou la perte affiché. */
private const val PREVIEW_NET_BILLETS = 200

/** Écran de fin [victory] ; [net] : gain (négatif : perte) d'un match misé, null pour un match sans mise. */
private fun end(victory: Boolean, net: Int?): BattleUiState {
    val ui = previewEnd(victory)
    val online = OnlineBattleUi(
        opponentName = "Blockbusters", over = true,
        stake = net?.let { OnlineStakeUi(stake = PREVIEW_NET_BILLETS / 2, net = it, balance = 1000) },
    )
    return ui.copy(online = online)
}

@Composable
private fun EndScreen(ui: BattleUiState) = ProvideMotionEnabled(false) {
    BattleContent(ui, BattleActions(), skipEndAnnouncement = true)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Fin : victoire sans mise")
@Composable private fun VictoryNoStakePreview() = EndScreen(end(victory = true, net = null))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Fin : défaite sans mise")
@Composable private fun DefeatNoStakePreview() = EndScreen(end(victory = false, net = null))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Fin : victoire avec mise (+200)")
@Composable private fun VictoryStakePreview() = EndScreen(end(victory = true, net = PREVIEW_NET_BILLETS))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Fin : défaite avec mise (-200)")
@Composable private fun DefeatStakePreview() = EndScreen(end(victory = false, net = -PREVIEW_NET_BILLETS))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, fontScale = 2f, uiMode = NIGHT, name = "Fin : défaite avec mise, police ×2")
@Composable private fun DefeatStakeLargeFontPreview() = EndScreen(end(victory = false, net = -PREVIEW_NET_BILLETS))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Fin : victoire avec mise, petit écran 360×640")
@Composable private fun VictoryStakeTightPreview() = EndScreen(end(victory = true, net = PREVIEW_NET_BILLETS))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Fin : défaite avec mise, petit écran 360×640")
@Composable private fun DefeatStakeTightPreview() = EndScreen(end(victory = false, net = -PREVIEW_NET_BILLETS))
