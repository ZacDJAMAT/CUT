package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardKind

/** Données d'un camp sur tout le plateau, calculées une fois par résolution (capacités « toutes salles »). */
data class CampContext(
    /** Bit r levé : au moins une carte non flop du camp en salle r. */
    val occupiedRoomsMask: Int,
    /** Films vivants du camp qui appartiennent à une saga (toutes salles). */
    val sagaFilmsAlive: Int,
    /** Séries vivantes du camp (toutes salles). */
    val seriesAlive: Int,
    /** ATK ajoutée à tous les films du camp (Vague 3D). */
    val globalAtkBonus: Int,
) {
    /** Nombre de salles occupées par le camp, hors [roomIndex] (-1 : aucune exclue). */
    fun occupiedOtherRooms(roomIndex: Int): Int {
        val mask = if (roomIndex >= 0) occupiedRoomsMask and (1 shl roomIndex).inv() else occupiedRoomsMask
        return Integer.bitCount(mask)
    }

    companion object {
        val NONE = CampContext(0, 0, 0, 0)

        fun of(state: BattleState, side: Side): CampContext = of(state.rooms, side, state.player(side).globalAtkBonus)

        fun of(rooms: List<RoomState>, side: Side, globalAtkBonus: Int): CampContext {
            var mask = 0
            var saga = 0
            var series = 0
            for (room in rooms) {
                for (s in room.seats(side)) {
                    if (s.flopped) continue
                    mask = mask or (1 shl room.index)
                    val def = s.card.def as? FilmDef ?: continue
                    if (def.sagaId != null) saga++
                    if (def.kind == CardKind.SERIES) series++
                }
            }
            return CampContext(mask, saga, series, globalAtkBonus)
        }
    }
}
