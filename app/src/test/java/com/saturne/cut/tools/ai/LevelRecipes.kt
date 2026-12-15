package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.deck.DeckRecipe

/**
 * Recettes de deck des anciens niveaux (avant plan-ia-boss.md, lot 1) : le jeu n'en a plus besoin, les bancs les gardent
 * comme decks de forces variées.
 */
val DifficultyLevel.recipe: DeckRecipe
    get() = when (this) {
        DifficultyLevel.ONE -> DeckRecipe(costDrop = 1, dropChance = 0.7, ranks = 0.0..0.5)
        DifficultyLevel.TWO -> DeckRecipe(costDrop = 1, dropChance = 0.5, ranks = 0.0..0.6)
        DifficultyLevel.THREE -> DeckRecipe(costDrop = 1, dropChance = 0.21, ranks = 0.3..0.8, castingLinks = 1)
        DifficultyLevel.FOUR -> DeckRecipe(ranks = 0.5..0.9, castingLinks = 1, mythicChance = 1.0)
        DifficultyLevel.FIVE -> DeckRecipe(ranks = 0.85..1.0, castingLinks = 2, saga = true, mythicChance = 1.0, minMythicCost = 5)
    }
