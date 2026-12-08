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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.AbandonButton
import com.saturne.cut.ui.components.battle.BattleLayout
import com.saturne.cut.ui.components.battle.EndTurnButton
import com.saturne.cut.ui.components.battle.board.EnergyOrb

/**
 * Barre du bas : abandon, orbe d'énergie, puis « Fin de tour » (bloqué pendant que les salles se battent).
 * Le chrono du tour ne tourne que si [turnClockRunning] ; à zéro, le tour se termine tout seul avec les cartes posées.
 */
@Composable
internal fun BottomBar(
    state: BattleTestUiState,
    /** Tour affiché dans le bouton ACTION : celui dont l'annonce est passée. */
    shownTurn: Int,
    compact: Boolean,
    tight: Boolean,
    turnClockRunning: Boolean,
    confirmAbandon: () -> Unit,
    actions: BattleActions,
) {
    val clock = rememberTurnClock(key = state.seed to state.turn, running = turnClockRunning, onExpire = actions.onEndTurn)
    val haptic = LocalHapticFeedback.current
    // Aucune carte jouable (énergie de départ trop basse ou épuisée par les poses) : le bouton ACTION ! appelle à appuyer
    val noPlayableCard = !state.isResolving && !state.isFinished && state.hand.none { (it.playCost ?: it.cost) <= state.energyLeft }
    Row(
        Modifier
            .fillMaxWidth()
            .height(if (tight) BattleLayout.bottomBarTightHeight else if (compact) BattleLayout.bottomBarCompactHeight else BattleLayout.bottomBarHeight)
            .padding(start = 12.dp, end = 12.dp, bottom = BattleLayout.bottomBarMargin),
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
        EndTurnButton(
            onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onEndTurn()
            },
            enabled = !state.isResolving && !state.isFinished,
            turn = maxOf(shownTurn, 1),
            maxTurns = state.maxTurns,
            progress = clock.fraction,
            urgent = clock.urgent.value,
            pulse = clock.pulsing.value,
            attention = noPlayableCard,
            modifier = Modifier.weight(1f),
        )
    }
}
