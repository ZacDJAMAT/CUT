package com.saturne.cut.domain.deck

import kotlin.math.max

/**
 * Note d'un deck : sa force seule, en points d'Elo contre un panel de decks de référence (0 = le niveau moyen du panel ; corrélation 0,875 et erreur de 59 Elo
 * sur des decks de test, écart-type de leur force : 120 Elo).
 * Formule rapide (coûts, notoriété, liens de casting, saga, mythique), ajustée hors ligne sur des simulations
 * (`DeckRatingTest`, CineClap/05-architecture/plan-ia-boss.md, lot 1). Valeurs [PROVISOIRE].
 */
object DeckRating {
    /** Les mesures du deck sur lesquelles la formule s'appuie, dans l'ordre de [WEIGHTS]. */
    fun features(deck: List<PoolCard>): DoubleArray {
        val films = deck.filter { !it.card.isPerson }
        val persons = deck.filter { it.card.isPerson }
        val ids = deck.mapTo(HashSet()) { it.card.id }
        val sagaCounts = films.mapNotNull { it.sagaId }.groupingBy { it }.eachCount()
        return doubleArrayOf(
            films.sumOf { (it.rank - 0.5) * it.card.cost },
            persons.sumOf { (it.rank - 0.5) * it.card.cost },
            films.sumOf { it.card.cost }.toDouble(),
            persons.sumOf { it.card.cost }.toDouble(),
            deck.firstOrNull { it.card.isMythic }?.card?.cost?.toDouble() ?: 0.0,
            persons.sumOf { p -> p.linkedWorks.count { it in ids } }.toDouble(),
            films.count { (sagaCounts[it.sagaId] ?: 0) >= 2 }.toDouble(),
        )
    }

    /** Note du deck [cards] ; une carte absente de [pool] est ignorée. */
    fun of(cards: List<DeckCard>, pool: DeckPool): Double = of(cards.mapNotNull { pool.find(it.id) })

    fun of(deck: List<PoolCard>): Double {
        val f = features(deck)
        var sum = INTERCEPT
        for (i in f.indices) sum += WEIGHTS[i] * f[i]
        return sum
    }

    /** Écart de [a] et [b] en Elo, vu de [a]. */
    fun gap(a: Double, b: Double): Double = max(-MAX_GAP, minOf(MAX_GAP, a - b))

    private const val MAX_GAP = 800.0
    private const val INTERCEPT = -744.736
    private val WEIGHTS = doubleArrayOf(5.5514, 1.7507, 33.3487, 4.3786, 2.8451, -4.1918, 5.6270)
}
