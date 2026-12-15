package com.saturne.cut.domain.battle.ai

/**
 * Les 5 niveaux de difficulté : la façon de jouer de l'IA seulement. Le deck adverse ne dépend plus du niveau mais du deck
 * du joueur ([OpponentDeckSource], CineClap/05-architecture/plan-ia-boss.md). Valeurs [PROVISOIRE].
 */
enum class DifficultyLevel(val number: Int, val thinking: ThinkingTime) {
    ONE(1, ThinkingTime(1_000)),
    TWO(2, ThinkingTime(2_000)),
    THREE(3, ThinkingTime(4_000)),
    FOUR(4, ThinkingTime(7_000)),
    FIVE(5, ThinkingTime(minMillis = 10_000, searchMillis = 14_000));

    /**
     * Une IA neuve du niveau. [thinkingScale] règle son temps de calcul (1 : celui de [thinking]) ; les tests le mettent à 0
     * pour ne pas attendre.
     */
    fun ai(thinkingScale: Double = 1.0, searchThreads: Int = SEARCH_THREADS): BattleAi = when (this) {
        ONE -> GreedyAi()
        TWO -> MixedAi(SmartAi(), GreedyAi(), 0.5)
        THREE -> StrategistAi(StrategistAiConfig(opponentSamples = 0, errorRate = 0.12))
        FOUR -> StrategistAi(StrategistAiConfig(opponentSamples = 24))
        FIVE -> SearchAi(SearchConfig(maxMillis = (thinking.searchMillis * thinkingScale).toLong(), parallelism = searchThreads))
    }

    companion object {
        /** Fils d'exécution du boss 5 [PROVISOIRE] : chaleur et batterie à mesurer sur un vrai téléphone. */
        const val SEARCH_THREADS = 3

        /** Niveau de numéro [number] ; un numéro inconnu est ramené au plus proche. */
        fun of(number: Int): DifficultyLevel = entries[(number - 1).coerceIn(0, entries.lastIndex)]
    }
}

/**
 * Délai de réflexion d'un niveau (CineClap/05-architecture/plan-ia-boss.md) : l'IA ne dévoile pas son coup avant [minMillis]
 * après l'ouverture du tour, ni après [MAX_MILLIS] ; [searchMillis] est le temps de calcul d'une recherche (0 : le calcul est
 * immédiat et seul le délai d'attente compte). Valeurs [PROVISOIRE].
 */
data class ThinkingTime(val minMillis: Long, val searchMillis: Long = 0) {
    companion object {
        /** Plafond de sécurité : le joueur a 30 s par tour. */
        const val MAX_MILLIS = 20_000L
    }
}
