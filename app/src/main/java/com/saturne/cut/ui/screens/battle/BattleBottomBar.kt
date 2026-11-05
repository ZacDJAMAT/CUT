package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.AbandonButton
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.EndTurnButton
import com.saturne.cut.ui.components.battle.EnergyOrb
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant

/** Barre du bas : abandon, orbe d'énergie, puis « Fin de tour » (ou « Passer » pendant le rejeu). */
@Composable
internal fun BottomBar(state: BattleTestUiState, replay: ReplayUi?, compact: Boolean, tight: Boolean, confirmAbandon: () -> Unit, actions: BattleActions) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (tight) BattleLayout.bottomBarTightHeight else if (compact) BattleLayout.bottomBarCompactHeight else BattleLayout.bottomBarHeight)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AbandonButton(
            onClick = confirmAbandon,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier.padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            EnergyOrb(
                remaining = state.energyLeft,
                total = state.energyTotal,
                size = if (tight) 56.dp else if (compact) 64.dp else 68.dp,
            )
        }
        if (replay != null) {
            SlantedButton(
                "Passer",
                onClick = actions.onSkipReplay,
                variant = SlantedVariant.ACTION,
                leaning = false,
                modifier = Modifier.weight(1f),
            )
        } else {
            EndTurnButton(
                onClick = actions.onEndTurn,
                enabled = !state.isResolving && !state.isFinished,
                turn = maxOf(state.turn, 1),
                maxTurns = state.maxTurns,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
