package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.Side

sealed interface PlanError {
    data class CardNotInHand(val instanceId: Int) : PlanError
    data class DuplicateCard(val instanceId: Int) : PlanError
    data class NotEnoughEnergy(val required: Int, val available: Int) : PlanError
    data class RoomFull(val roomIndex: Int) : PlanError
    data class InvalidRoom(val roomIndex: Int) : PlanError

    /** Salle fermée par Porte fermée (Psychose, quel que soit son camp). */
    data class RoomLocked(val roomIndex: Int) : PlanError

    /** L'effet de la salle refuse cette carte (Exclusif, Guichet). */
    data class CardNotAllowed(val roomIndex: Int) : PlanError

    /** La carte ne peut pas être déplacée vers cette salle (Cinéma Ambulant). */
    data class MoveNotAllowed(val roomIndex: Int) : PlanError
}

sealed interface TurnResolution {
    data class Resolved(val state: BattleState) : TurnResolution
    data class Rejected(val side: Side, val error: PlanError) : TurnResolution
}
