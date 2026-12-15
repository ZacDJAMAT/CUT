package com.saturne.cut.domain.battle.ai

/**
 * Les 5 niveaux de difficulté : la façon de jouer de l'IA seulement. Le deck adverse ne dépend plus du niveau mais du deck
 * du joueur ([OpponentDeckSource], CineClap/05-architecture/plan-ia-boss.md). Valeurs [PROVISOIRE].
 */
enum class DifficultyLevel(val number: Int) {
    ONE(1), TWO(2), THREE(3), FOUR(4), FIVE(5);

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
