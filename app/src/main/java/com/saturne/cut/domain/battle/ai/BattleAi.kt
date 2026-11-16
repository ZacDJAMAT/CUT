package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** IA de simulation : produit un plan toujours légal à partir de la vue du joueur. */
fun interface BattleAi {
    fun plan(view: PlayerView, random: Random): TurnPlan
}
