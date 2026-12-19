package com.saturne.cut.domain.deck

import kotlin.math.abs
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
    /** Nombre maximal de mythiques quand la recette en tire : de 1 à ce nombre, selon le tirage. */
    val maxMythics: Int = 1,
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
            var left = if (recipe.maxMythics <= 1) 1 else random.nextInt(1, recipe.maxMythics + 1)
            for (mythic in pool.mythics.filter { it.card.cost >= recipe.minMythicCost }.shuffled(random)) {
                if (left == 0) break
                if (place(mythic, mythic.card.cost.coerceAtMost(largest))) left--
            }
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

    /**
     * Deck dont la note ([DeckRating]) est proche de [target], dans la structure imposée aux joueurs : des recettes tirées au
     * sort d'abord, puis des remplacements carte par carte. S'arrête dès que l'écart tient dans [tolerance] ; sinon rend le
     * plus proche trouvé (une cible hors de portée donne le deck le plus fort ou le plus faible). Déterministe pour un [Random]. Une mythique n'entre dans le deck que si [allowMythic] :
     * l'adversaire n'en a pas quand le joueur n'en a pas. Il en a au plus [maxMythics] (1 par défaut).
     */
    fun generateNear(
        pool: DeckPool, target: Double, tolerance: Double, random: Random, allowMythic: Boolean, maxMythics: Int = 1,
    ): List<DeckCard> {
        fun rate(deck: List<DeckCard>) = DeckRating.of(deck, pool)
        var best = generate(pool, randomRecipe(random, allowMythic, maxMythics), random)
        var bestGap = abs(rate(best) - target)
        for (attempt in 1 until RECIPE_ATTEMPTS) {
            if (bestGap <= tolerance) return best
            val deck = generate(pool, randomRecipe(random, allowMythic, maxMythics), random)
            val gap = abs(rate(deck) - target)
            if (gap < bestGap) { best = deck; bestGap = gap }
        }
        repeat(SWAP_ATTEMPTS) {
            if (bestGap <= tolerance) return best
            val i = random.nextInt(best.size)
            val old = best[i]
            if (old.isMythic) return@repeat
            val cost = (old.cost + random.nextInt(-1, 2)).coerceAtLeast(1)
            val used = best.mapTo(HashSet()) { it.id }
            val replacement = pool.of(old.isPerson, cost).filter { it.card.id !in used }.randomOrNull(random) ?: return@repeat
            val deck = best.toMutableList().also { it[i] = replacement.card }
            if (!DeckRules.layout(deck).isComplete) return@repeat
            val gap = abs(rate(deck) - target)
            if (gap < bestGap) { best = deck; bestGap = gap }
        }
        return best
    }

    /** Recette tirée au sort, assez variée pour couvrir toutes les forces de deck. */
    private fun randomRecipe(random: Random, allowMythic: Boolean, maxMythics: Int): DeckRecipe {
        val low = random.nextDouble(0.0, 0.8)
        return DeckRecipe(
            costDrop = random.nextInt(0, 3), dropChance = random.nextDouble(),
            ranks = low..(low + random.nextDouble(0.2, 1.2 - low)).coerceAtMost(1.0),
            castingLinks = random.nextInt(0, 4), saga = random.nextBoolean(), mythicChance = if (allowMythic) random.nextDouble() else 0.0, maxMythics = maxMythics,
        )
    }

    private const val RECIPE_ATTEMPTS = 40
    private const val SWAP_ATTEMPTS = 120
    private const val SAGA_ATTEMPTS = 40
}
