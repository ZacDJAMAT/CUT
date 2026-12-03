package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.deck.DeckRecipe

/**
 * Les 5 niveaux de difficulté : la façon de jouer de l'IA et la recette de son deck (CineClap/05-architecture/plan-ia.md).
 * Valeurs [PROVISOIRE], calibrées par `AiLevelsTest`.
 */
enum class DifficultyLevel(val number: Int, val recipe: DeckRecipe) {
    ONE(1, DeckRecipe(costDrop = 1, dropChance = 0.7, ranks = 0.0..0.5)),
    TWO(2, DeckRecipe(costDrop = 1, dropChance = 0.5, ranks = 0.0..0.6)),
    THREE(3, DeckRecipe(costDrop = 1, dropChance = 0.21, ranks = 0.3..0.8, castingLinks = 1)),
    FOUR(4, DeckRecipe(ranks = 0.5..0.9, castingLinks = 1, mythicChance = 1.0)),
    FIVE(5, DeckRecipe(ranks = 0.85..1.0, castingLinks = 2, saga = true, mythicChance = 1.0, minMythicCost = 5));

    /** Une IA neuve du niveau. */
    fun ai(): BattleAi = when (this) {
        ONE -> GreedyAi()
        TWO -> MixedAi(SmartAi(), GreedyAi(), 0.5)
        THREE -> StrategistAi(StrategistAiConfig(opponentSamples = 0, errorRate = 0.2))
        FOUR -> StrategistAi(StrategistAiConfig(opponentSamples = 0))
        FIVE -> StrategistAi()
    }

    companion object {
        /** Niveau de numéro [number] ; un numéro inconnu est ramené au plus proche. */
        fun of(number: Int): DifficultyLevel = entries[(number - 1).coerceIn(0, entries.lastIndex)]
    }
}
