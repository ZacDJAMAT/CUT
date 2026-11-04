package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.model.*

/** Vue d'une salle pour un joueur. [effect] vaut NEUTRAL tant que la salle n'est pas révélée. */
data class RoomView(
    val index: Int,
    val revealed: Boolean,
    val effect: RoomEffect,
    val mine: List<SeatedCard>,
    val theirs: List<SeatedCard>,
)

/**
 * Ce qu'un joueur a le droit de savoir : sa main et son énergie, le plateau (public) et les effets
 * des salles révélées. Ni la main ni le deck adverses.
 */
data class PlayerView(
    val side: Side,
    val turn: Int,
    val energy: Int,
    val hand: List<CardInstance>,
    val rooms: List<RoomView>,
    val config: BattleConfig,
) {
    companion object {
        fun of(state: BattleState, side: Side, config: BattleConfig): PlayerView = PlayerView(
            side = side,
            turn = state.turn,
            energy = state.player(side).energy,
            hand = state.player(side).hand,
            rooms = state.rooms.map {
                RoomView(it.index, it.revealed, it.activeEffect, it.seats(side), it.seats(side.opponent))
            },
            config = config,
        )
    }
}
