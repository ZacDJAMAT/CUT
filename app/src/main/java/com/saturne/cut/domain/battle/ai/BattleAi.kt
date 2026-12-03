package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.NoOpSink
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** IA : produit un plan toujours légal à partir de la vue du joueur. */
fun interface BattleAi {
    fun plan(view: PlayerView, random: Random): TurnPlan

    /** Vrai si le plan contient déjà les déplacements voulus (Cinéma Ambulant) : [TravelMoves] n'est alors pas ajouté. */
    val handlesMoves: Boolean get() = false

    /** Rushes : identifiant de la carte gardée parmi [PlayerView.rushes] ; par défaut la plus chère. */
    fun chooseRushes(view: PlayerView, random: Random): Int? = view.rushes.maxByOrNull { it.def.cost }?.instanceId
}

/** Fait le choix des Rushes de [side] s'il en a un en attente, avant qu'il prépare son plan. */
fun BattleAi.takeRushes(
    state: BattleState, side: Side, config: BattleConfig, random: Random, sink: EventSink = NoOpSink,
): BattleState {
    if (state.player(side).rushes.isEmpty()) return state
    val id = chooseRushes(PlayerView.of(state, side, config), random)
    val next = if (id == null) state else BattleEngine.chooseRushes(state, side, id, sink)
    // Réponse hors des cartes proposées : le choix d'office évite de laisser la partie en attente
    return if (next === state) BattleEngine.autoChooseRushes(state, side, sink) else next
}
