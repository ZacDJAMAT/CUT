package com.saturne.cut.domain.battle.model

sealed interface BattleAction

/** Pose d'une carte de la main dans une salle (révélée ou non). */
data class PlaceCard(val instanceId: Int, val roomIndex: Int) : BattleAction

/** Choix de Choisis ton histoire (Bandersnatch). */
enum class StatChoice { ATK, PV }

/**
 * Poses d'un joueur pour un tour. L'ordre des poses fixe l'ordre des sièges.
 * [choices] : choix par instanceId de carte posée (Bandersnatch) ; sans choix, ATK.
 */
data class TurnPlan(val placements: List<PlaceCard>, val choices: Map<Int, StatChoice> = emptyMap()) {
    companion object {
        val EMPTY = TurnPlan(emptyList())
    }
}
