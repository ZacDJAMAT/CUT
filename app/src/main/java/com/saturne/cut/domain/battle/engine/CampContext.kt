package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.Side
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
    /** PV ajoutés à tous les films du camp (Vague 3D). */
    val globalPvBonus: Int = 0,
    /** Films et séries vivants du camp (toutes salles). */
    val filmsAlive: Int = 0,
) {
    /** Nombre de salles occupées par le camp, hors [roomIndex] (-1 : aucune exclue). */
    fun occupiedOtherRooms(roomIndex: Int): Int {
        val mask = if (roomIndex >= 0) occupiedRoomsMask and (1 shl roomIndex).inv() else occupiedRoomsMask
        return Integer.bitCount(mask)
    }

    companion object {
        val NONE = CampContext(0, 0, 0, 0)

        fun of(state: BattleState, side: Side): CampContext =
            of(state.rooms, side, state.player(side).globalAtkBonus, state.player(side).globalPvBonus)

        fun of(rooms: List<RoomState>, side: Side, globalAtkBonus: Int, globalPvBonus: Int = 0): CampContext {
            var mask = 0
            var saga = 0
            var series = 0
            var films = 0
            for (room in rooms) {
                for (s in room.seats(side)) {
                    if (s.flopped) continue
                    mask = mask or (1 shl room.index)
                    val def = s.card.def as? FilmDef ?: continue
                    films++
                    if (def.sagaId != null) saga++
                    if (def.kind == CardKind.SERIES) series++
                }
            }
            return CampContext(mask, saga, series, globalAtkBonus, globalPvBonus, films)
        }
    }
}
