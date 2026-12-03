package com.saturne.cut.domain.deck

import kotlin.random.Random

/**
 * Carte candidate pour un deck de l'IA. [rank] : place de sa notoriété parmi les cartes de même type et de même coût, de 0
 * à 1 (à coût égal, plus haut vaut un peu plus : calcul-stats.md section 2). [linkedWorks] : films et séries liés par
 * casting à une personne.
 */
data class PoolCard(
    val card: DeckCard,
    val rank: Double,
    val sagaId: Int? = null,
    val linkedWorks: List<Int> = emptyList(),
)

/** Carte du catalogue avant classement : [notoriety] ne sert qu'à comparer des cartes de même type et de même coût. */
data class PoolEntry(
    val card: DeckCard,
    val notoriety: Double,
    val sagaId: Int? = null,
    val linkedWorks: List<Int> = emptyList(),
)

/** Toutes les cartes dans lesquelles piocher, rangées pour le générateur. À construire une fois. */
class DeckPool(cards: List<PoolCard>) {
    private val byId: Map<Int, PoolCard> = cards.associateBy { it.card.id }
    private val plain = cards.filter { !it.card.isMythic }.groupBy { it.card.isPerson to it.card.cost }
    val mythics: List<PoolCard> = cards.filter { it.card.isMythic && !it.card.isPerson }
    val sagas: List<List<PoolCard>> = cards.filter { it.sagaId != null && !it.card.isMythic }
        .groupBy { it.sagaId }.values.filter { it.size >= 2 }

    fun find(id: Int): PoolCard? = byId[id]

    fun of(isPerson: Boolean, cost: Int): List<PoolCard> = plain[isPerson to cost].orEmpty()

    companion object {
        /** Classe chaque carte par notoriété parmi les cartes de même type et de même coût. */
        fun fromNotoriety(entries: List<PoolEntry>): DeckPool {
            val ranks = HashMap<Int, Double>(entries.size * 2)
            for (group in entries.groupBy { it.card.isPerson to it.card.cost }.values) {
                val sorted = group.sortedWith(compareBy({ it.notoriety }, { it.card.id }))
                sorted.forEachIndexed { i, e -> ranks[e.card.id] = if (sorted.size == 1) 1.0 else i.toDouble() / (sorted.size - 1) }
            }
            // Rangées par id : le tirage ne dépend pas de l'ordre de lecture de la base
            return DeckPool(entries.sortedBy { it.card.id }.map { PoolCard(it.card, ranks.getValue(it.card.id), it.sagaId, it.linkedWorks) })
        }
    }
}

/** Comment composer le deck d'un niveau (CineClap/05-architecture/plan-ia.md, lot 4). */
data class DeckRecipe(
    /** Coût retiré au maximum d'une case, avec la probabilité [dropChance] (jamais sous 1). */
    val costDrop: Int = 0,
    val dropChance: Double = 0.0,
    /** Places de notoriété acceptées à coût égal. */
    val ranks: ClosedFloatingPointRange<Double> = 0.0..1.0,
    /** Films ou séries choisis parce qu'une personne du deck leur est liée. */
    val castingLinks: Int = 0,
    /** Cherche deux films d'une même saga. */
    val saga: Boolean = false,
    val mythicChance: Double = 0.0,
    val minMythicCost: Int = 0,
)

/**
 * Deck tiré au hasard selon une recette, dans la structure imposée aux joueurs (composition-decks.md, [DeckRules]).
 * Déterministe pour un [Random] donné.
 */
object DeckGenerator {
    /** Les 12 cartes, films et séries puis personnes. */
    fun generate(pool: DeckPool, recipe: DeckRecipe, random: Random): List<DeckCard> {
        fun target(max: Int) = if (random.nextDouble() < recipe.dropChance) (max - recipe.costDrop).coerceAtLeast(1) else max
        val filmCosts = DeckStructure.FILM_MAX_COSTS.map(::target)
        val films = arrayOfNulls<PoolCard>(filmCosts.size)
        val used = HashSet<Int>()

        fun pick(isPerson: Boolean, cost: Int): PoolCard {
            val all = pool.of(isPerson, cost).filter { it.card.id !in used }
            val ranked = all.filter { it.rank in recipe.ranks }
            return (ranked.ifEmpty { all }).random(random).also { used += it.card.id }
        }

        val persons = DeckStructure.PERSON_MAX_COSTS.map { pick(true, target(it)) }

        /** Met [card] dans la case libre de coût visé le plus proche qui l'accepte ; faux s'il n'y en a pas. */
        fun place(card: PoolCard, cost: Int = card.card.cost): Boolean {
            if (card.card.id in used) return false
            val slot = filmCosts.indices.filter { films[it] == null && filmCosts[it] >= cost }.minByOrNull { filmCosts[it] }
            if (slot == null || filmCosts[slot] != cost) return false
            films[slot] = card
            used += card.card.id
            return true
        }

        if (random.nextDouble() < recipe.mythicChance) {
            val largest = DeckStructure.FILM_MAX_COSTS.max()
            // La mythique de coût 6 entre dans la plus grosse case de films
            pool.mythics.filter { it.card.cost >= recipe.minMythicCost }.shuffled(random)
                .firstOrNull { place(it, it.card.cost.coerceAtMost(largest)) }
        }
        var linked = 0
        for (person in persons.shuffled(random)) {
            if (linked >= recipe.castingLinks) break
            val works = person.linkedWorks.mapNotNull { pool.find(it) }.filter { !it.card.isMythic }.shuffled(random)
            // Les mieux placés d'abord, sans exiger la bande de la recette : un lien vaut plus qu'un rang
            if (works.sortedByDescending { it.rank in recipe.ranks }.any { place(it) }) linked++
        }
        if (recipe.saga && pool.sagas.isNotEmpty()) {
            for (attempt in 0 until SAGA_ATTEMPTS) {
                val films2 = pool.sagas.random(random).filter { it.card.id !in used }.shuffled(random)
                val free = filmCosts.indices.filter { films[it] == null }.map { filmCosts[it] }.toMutableList()
                val fitting = films2.filter { free.remove(it.card.cost) }.take(2)
                if (fitting.size == 2) {
                    fitting.forEach { place(it) }
                    break
                }
            }
        }
        for (i in filmCosts.indices) if (films[i] == null) films[i] = pick(false, filmCosts[i])
        return films.mapNotNull { it?.card } + persons.map { it.card }
    }

    private const val SAGA_ATTEMPTS = 40
}
