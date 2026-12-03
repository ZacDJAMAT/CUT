package com.saturne.cut.domain.battle.model

sealed interface BattleAction

/**
 * Pose d'une carte de la main dans une salle (révélée ou non). [replaces] : carte flop visée, que la nouvelle remplace
 * (Doublure) ; null : un siège libre, sinon le choix par défaut de la salle.
 */
data class PlaceCard(val instanceId: Int, val roomIndex: Int, val replaces: Int? = null) : BattleAction

/** Choix de Choisis ton histoire (Bandersnatch). */
enum class StatChoice { ATK, PV }

/**
 * Poses d'un joueur pour un tour. L'ordre des poses fixe l'ordre des sièges.
 * [choices] : choix par instanceId de carte posée (Bandersnatch) ; sans choix, PV.
 */
data class TurnPlan(val placements: List<PlaceCard>, val choices: Map<Int, StatChoice> = emptyMap()) {
    companion object {
        val EMPTY = TurnPlan(emptyList())
    }
}
