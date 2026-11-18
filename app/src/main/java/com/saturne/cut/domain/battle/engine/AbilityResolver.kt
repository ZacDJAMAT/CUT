package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*

/** Capacités mythiques « à la révélation » (mythiques.md, plan paliers 2 à 4) et règles de salle qui en dépendent. */
internal object AbilityResolver {
    /**
     * Résout, après la pose et avant les auras, les capacités des cartes posées ce tour. Le camp A passe en premier aux
     * tours impairs, le camp B aux tours pairs.
     */
    fun onReveal(state: BattleState, planA: TurnPlan, planB: TurnPlan, config: BattleConfig, sink: EventSink): BattleState = state

    /** Temps figé : le tour de l'arrivée de Matrix vivante, aucune carte de sa salle ne subit de dégâts. */
    fun isFrozen(room: RoomState, turn: Int): Boolean =
        room.seatsA.any { isFreezing(it, turn) } || room.seatsB.any { isFreezing(it, turn) }

    private fun isFreezing(s: SeatedCard, turn: Int): Boolean =
        AuraCalculator.isActive(s, MythicAbility.TEMPS_FIGE) && s.placedTurn == turn
}
