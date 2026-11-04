package com.saturne.cut.domain.battle.model

sealed interface BattleAction

/** Pose d'une carte de la main dans une salle (révélée ou non). */
data class PlaceCard(val instanceId: Int, val roomIndex: Int) : BattleAction

/** Poses d'un joueur pour un tour. L'ordre des poses fixe l'ordre des sièges. */
data class TurnPlan(val placements: List<PlaceCard>) {
    companion object {
        val EMPTY = TurnPlan(emptyList())
    }
}
