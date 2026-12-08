package com.saturne.cut.ui.screens.battle

import com.saturne.cut.ui.components.battle.board.boardDraggable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.board.ACTIVE_ROOM_ZOOM
import com.saturne.cut.ui.components.battle.BattleDensity
import com.saturne.cut.ui.components.battle.board.BattleDropState
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.board.DragHover
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.board.RoomFocus
import com.saturne.cut.ui.components.battle.board.RoomTile
import com.saturne.cut.ui.components.battle.roomColumnWidthDp
import com.saturne.cut.ui.components.battle.roomContentHeightDp
import com.saturne.cut.ui.components.battle.board.replaceDropTarget
import com.saturne.cut.ui.components.battle.board.roomDropTarget
import com.saturne.cut.ui.components.battle.roomFit
import com.saturne.cut.ui.components.battle.roomStelaGapDp
import com.saturne.cut.ui.components.battle.roomsVerticalMarginDp

/**
 * Les trois salles. Lit l'état de survol ici (et pas dans l'écran entier) : un survol ne recompose que cette rangée.
 * Les salles gardent leur hauteur naturelle (cartes compactes autour de la stèle) : elles ne s'étirent pas pour remplir la zone.
 * Elles se placent en haut, sous une petite marge ; la place en trop reste libre entre le plateau et la main.
 */
@Composable
internal fun RoomsRow(
    state: BattleTestUiState,
    dropState: BattleDropState,
    density: BattleDensity,
    interactive: Boolean,
    /** Légalité de la pose d'une carte dans une salle : sert à éclairer les salles où la carte choisie au toucher peut aller. */
    canPlace: (String, Int, String?) -> Boolean,
    onRoomClick: (Int) -> Unit,
    onRoomLongClick: (Int) -> Unit,
    onLaneClick: (Int) -> Unit,
    onCardClick: (CardFaceUi) -> Unit,
    onCardUndo: (String) -> Unit,
    /** Reçoit la hauteur (en px, repère de la fenêtre) du centre de la rangée, sur lequel est centré le plateau en fond. */
    onBoardCenter: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** Image du déroulé en cours : met en avant la salle qui se bat et estompe les autres. */
    combat: CombatUi? = null,
    /** Cinéma Ambulant : carte du plateau déposée dans une autre salle. */
    onMoveCard: (String, Int) -> Unit = { _, _ -> },
) {
    BoxWithConstraints(modifier) {
        // Marge haute et basse toujours présentes : les cartes ne touchent ni la barre du haut ni la main
        val margin = roomsVerticalMarginDp(density)
        // Place réservée au zoom de la salle en cours : la rangée la clippe, elle ne doit jamais rogner ses cartes ni son tapis
        val zoomHeadroom = (maxHeight.value - 2f * margin) * (ACTIVE_ROOM_ZOOM - 1f) / 2f
        val edge = margin + zoomHeadroom
        val zoneTile = maxHeight.value - 2f * edge
        // Hauteur naturelle des salles, réduite seulement si la zone manque de place (voir roomFit)
        val fit = roomFit(zoneTile, roomColumnWidthDp(maxWidth.value, state.rooms.size), roomStelaGapDp(density))
        val tileHeight = minOf(zoneTile, roomContentHeightDp(fit))
        Row(
            Modifier
                .onGloballyPositioned { coords ->
                    onBoardCenter(coords.positionInRoot().y + coords.size.height / 2f)
                }
                .fillMaxWidth()
                .height((tileHeight + 2f * edge).dp)
                .padding(horizontal = 6.dp, vertical = edge.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val selectedId = state.selectedCardId
            // Cinéma Ambulant : glisser une carte du plateau vers une autre salle
            val boardDrag: @Composable (CardFaceUi) -> Modifier = { card ->
                Modifier.boardDraggable(dropState, card, { to -> canPlace(card.id, to, null) }) { to -> onMoveCard(card.id, to) }
            }
            // Loge : le siège central ne s'ouvre qu'à un acteur ou un réalisateur
            val movingId = dropState.draggedCardId ?: selectedId
            val personInHand = movingId != null && state.hand.any { it.id == movingId && it.personBonus != null }
            state.rooms.forEach { room ->
                key(room.index) {
                    // Carte choisie au toucher : les salles où elle est posable s'éclairent (cadre doré et emplacements), comme pendant un glisser
                    val tapHover = if (interactive && selectedId != null && canPlace(selectedId, room.index, null)) DragHover.VALID else DragHover.NONE
                    RoomTile(
                        room,
                        Modifier.weight(1f).fillMaxHeight().roomDropTarget(dropState, room.index),
                        hover = dropState.hoverFor(room.index).takeIf { it != DragHover.NONE } ?: tapHover,
                        focus = when {
                            combat?.focusRoom == null -> RoomFocus.NONE
                            combat.focusRoom == room.index -> RoomFocus.ACTIVE
                            else -> RoomFocus.DIMMED
                        },
                        attack = if (combat?.focusRoom == room.index) combat.attack else RoomAttack.NONE,
                        targetable = interactive && selectedId != null,
                        density = density,
                        onClick = { onRoomClick(room.index) },
                        onLongClick = { onRoomLongClick(room.index) },
                        onLaneClick = { onLaneClick(room.index) },
                        onCardClick = onCardClick,
                        onCardUndo = onCardUndo,
                        centerOpen = personInHand,
                        // Doublure : les flops remplaçables s'allument dès qu'une carte est choisie ou glissée
                        showReplaceable = interactive && movingId != null,
                        hoveredTarget = dropState.hoveredTarget,
                        replaceTarget = { id -> Modifier.replaceDropTarget(dropState, room.index, id) },
                        boardDrag = if (!interactive) null else boardDrag,
                        selectedCardId = dropState.boardCard?.id ?: selectedId,
                    )
                }
            }
        }
    }
}
