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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.BattleDropState
import com.saturne.cut.ui.components.battle.HandFan
import com.saturne.cut.ui.components.battle.handAreaHeight

/** Zone de la main : la main elle-même, ou le texte du rejeu, ou le bouton de fin de partie. */
@Composable
internal fun HandArea(state: BattleTestUiState, replay: ReplayUi?, dropState: BattleDropState, density: BattleDensity, actions: BattleActions) {
    val areaHeight = handAreaHeight(density)
    when {
        replay != null -> Column(
            Modifier.fillMaxWidth().height(areaHeight).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                replay.caption, color = BattleColors.OnDark, fontSize = 17.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text("${replay.index + 1}/${replay.count}", color = BattleColors.OnDarkMuted, fontSize = 12.sp)
        }
        state.isFinished -> Column(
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
            canDropOn = { card, room -> actions.canPlace(card.id, room) },
            onTap = { actions.onSelectCard(it.id) },
            onDragStart = {},
            onDrop = { card, room -> actions.onDropCard(card.id, room) },
            onInvalidDrop = { card, room -> actions.onInvalidPlacement(card.id, room) },
            onLongPress = { actions.onShowDetail(it.id) },
            refusalShowsFeedback = { card, room -> actions.refusalShowsFeedback(card.id, room) },
        )
    }
}
