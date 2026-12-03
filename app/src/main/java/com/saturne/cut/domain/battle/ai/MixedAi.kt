package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/**
 * Joue chaque tour comme [strong] avec la probabilité [strongShare], sinon comme [weak] : un niveau entre deux IA dont
 * l'écart serait trop grand. Aucune des deux ne doit gérer les déplacements, pour que [TravelMoves] reste ajouté.
 */
class MixedAi(private val strong: BattleAi, private val weak: BattleAi, private val strongShare: Double) : BattleAi {
    init {
        require(!strong.handlesMoves && !weak.handlesMoves) { "les deux IA doivent laisser les déplacements à TravelMoves" }
    }

    override fun plan(view: PlayerView, random: Random): TurnPlan =
        (if (random.nextDouble() < strongShare) strong else weak).plan(view, random)
}
