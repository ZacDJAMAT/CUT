package com.saturne.cut.ui.screens.battle.preview

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleContent
import com.saturne.cut.ui.screens.battle.BattleUiState
import com.saturne.cut.ui.screens.battle.online.OnlineBattleUi
import com.saturne.cut.ui.screens.battle.online.OnlineStakeUi

/*
 * Aperçus de la mise du Clap! (matchs de la recherche d'adversaire) : toujours l'écran de combat entier, tel qu'en partie.
 * Le montant sous le clap est le pot (la mise des deux joueurs), la cagnotte est sous ma bannière. En mode interactif, l'écran de
 * début de partie rejoue la vraie séquence : annonce du tour, puis les billets de ma cagnotte et de la bannière adverse
 * partent vers la mise.
 */

private const val NIGHT = Configuration.UI_MODE_NIGHT_YES

/** [ui] devenu un match de la recherche d'adversaire, avec la mise [stake]. */
private fun staked(ui: BattleUiState, stake: OnlineStakeUi): BattleUiState =
    ui.copy(online = OnlineBattleUi(opponentName = "Blockbusters", stake = stake))

@Composable
private fun Screen(ui: BattleUiState) = BattleContent(ui, BattleActions())

/** Début de partie : mise à 0, puis les billets partent quand le tour commence (mode interactif pour le voir). */
@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Mise : début de partie (interactif)")
@Composable private fun StakeStartPreview() = Screen(staked(previewAct1(), OnlineStakeUi(stake = 50, canClap = true, balance = 1000)))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Mise : en cours, 100 (50 chacun)")
@Composable private fun Stake50Preview() = Screen(staked(previewCombat(), OnlineStakeUi(stake = 50, canClap = true, balance = 1000)))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Mise : Clap! adverse, 200 (100 chacun)")
@Composable private fun OpponentClapPreview() =
    Screen(staked(previewCombat(), OnlineStakeUi(stake = 100, canClap = true, opponentClapTurn = 3, balance = 1000)))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Mise : mon Clap! fait, 200")
@Composable private fun MyClapPreview() = Screen(staked(previewCombat(), OnlineStakeUi(stake = 100, clapped = true, balance = 1000)))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Mise : dernier tour, 400, Clap! grisé")
@Composable private fun LastTurnPreview() =
    Screen(staked(previewCombat(), OnlineStakeUi(stake = 200, base = 150, lastTurnBonus = true, clapped = true, opponentClapTurn = 2, balance = 1000)))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = NIGHT, name = "Mise : match sans mise")
@Composable private fun NoStakePreview() = Screen(previewCombat().copy(online = OnlineBattleUi(opponentName = "Blockbusters")))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 640, uiMode = NIGHT, name = "Mise : petit écran 360×640")
@Composable private fun TightPreview() = Screen(staked(previewCombat(), OnlineStakeUi(stake = 100, canClap = true, balance = 1000)))

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, fontScale = 2f, uiMode = NIGHT, name = "Mise : police ×2")
@Composable private fun LargeFontPreview() = Screen(staked(previewCombat(), OnlineStakeUi(stake = 200, base = 150, lastTurnBonus = true, balance = 1000)))
