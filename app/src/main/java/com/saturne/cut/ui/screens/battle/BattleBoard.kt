package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.BattleDropState
import com.saturne.cut.ui.components.battle.CardFaceUi
import com.saturne.cut.ui.components.battle.RoomTile
import com.saturne.cut.ui.components.battle.roomDropTarget

/** Les trois salles. Lit l'état de survol ici (et pas dans l'écran entier) : un survol ne recompose que cette rangée. */
@Composable
internal fun RoomsRow(
    state: BattleTestUiState,
    dropState: BattleDropState,
    density: BattleDensity,
    interactive: Boolean,
    onRoomClick: (Int) -> Unit,
    onRoomLongClick: (Int) -> Unit,
    onCardLongClick: (CardFaceUi) -> Unit,
    onCardUndo: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .graphicsLayer {
                // Effet 3D isométrique
                rotationX = 16f
                cameraDistance = 14f * this.density
                translationY = -15f * this.density
            }
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        state.rooms.forEach { room ->
            key(room.index) {
                RoomTile(
                    room,
                    Modifier.weight(1f).fillMaxHeight().roomDropTarget(dropState, room.index),
                    hover = dropState.hoverFor(room.index),
                    targetable = interactive && state.selectedCardId != null,
                    density = density,
                    onClick = { onRoomClick(room.index) },
                    onLongClick = { onRoomLongClick(room.index) },
                    onCardLongClick = onCardLongClick,
                    onCardUndo = onCardUndo,
                )
            }
        }
    }
}
