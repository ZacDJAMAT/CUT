package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.board.BattleDropState
import com.saturne.cut.ui.components.battle.board.HandCardSpots
import com.saturne.cut.ui.components.battle.board.HandFan
import com.saturne.cut.ui.components.battle.board.handAreaHeight

/**
 * Zone de la main : la main elle-même (toujours visible, bloquée pendant la résolution), ou, une fois le panneau de fin apparu
 * ([showEndMessage]), le titre de la partie avec le bouton pour le revoir.
 */
@Composable
internal fun HandArea(
    state: BattleTestUiState, dropState: BattleDropState, density: BattleDensity, actions: BattleActions, showEndMessage: Boolean,
    spots: HandCardSpots? = null, hiddenCardId: String? = null,
) {
    val areaHeight = handAreaHeight(density)
    val haptic = LocalHapticFeedback.current
    // Carte glissée : un tic en entrant dans une salle où elle peut être posée
    LaunchedEffect(dropState, haptic) {
        snapshotFlow { dropState.hoveredRoom.takeIf { dropState.hoverValid } }.collect { room ->
            if (room != null) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    when {
        showEndMessage -> Column(
            Modifier.fillMaxWidth().height(areaHeight).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(state.endGame?.title ?: "Partie terminée", color = BattleColors.Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
            TextButton(onClick = actions.onShowEndGame, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Revoir le résultat", color = BattleColors.OnDark, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        else -> HandFan(
            cards = state.hand,
            energyAvailable = state.energyLeft,
            selectedCardId = state.selectedCardId,
            dropState = dropState,
            density = density,
            canDropOn = { card, room, target -> actions.canPlace(card.id, room, target) },
            onTap = { actions.onSelectCard(it.id) },
            onDragStart = {},
            onDrop = { card, room, target ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                actions.onDropCard(card.id, room, target)
            },
            onLongPress = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                actions.onShowDetail(it.id)
            },
            drawn = state.drawnIds,
            returning = state.returningIds,
            spots = spots,
            hiddenCardId = hiddenCardId,
        )
    }
}
