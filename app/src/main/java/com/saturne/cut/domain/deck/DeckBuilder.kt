package com.saturne.cut.domain.deck

import com.saturne.cut.domain.battle.model.SagaValues
import kotlin.math.abs

/**
 * Ce que le constructeur automatique sait d'une carte. [atk] et [pv] : films et séries ; [bonus] : personnes, dans le rôle
 * [isDirector]. [linkedWorks] : ids des films et séries liés par casting à une personne.
 */
data class BuilderCard(
    val card: DeckCard,
    val atk: Int = 0,
    val pv: Int = 0,
    val bonus: Int = 0,
    val isDirector: Boolean = false,
    val sagaId: Int? = null,
    val linkedWorks: Set<Int> = emptySet(),
) {
    val id: Int get() = card.id
}

/** Poids de la note d'un deck, en points de stats. Valeurs [PROVISOIRE], vérifiées par `DeckBuilderSimulationTest`. */
data class BuilderWeights(
    /** Films qu'une personne sert en moyenne : son bonus compte autant de fois. */
    val personReach: Double = 2.5,
    /** Chance qu'une personne et un film lié se retrouvent dans la même salle (le multiplicateur gagne alors un bonus). */
    val linkChance: Double = 0.6,
    /** Chance que deux films d'une saga se retrouvent dans la même salle ; plus faible pour les films chers. */
    val sagaChance: Double = 0.35,
    val expensiveSagaChance: Double = 0.1,
    val expensiveSagaCost: Int = 4,
    /** La capacité d'une mythique, que ses stats (celles d'une carte moins chère) ne disent pas. */
    val mythicAbility: Double = 20.0,
    /** Par acteur ou réalisateur au-delà de la moitié des personnes. */
    val roleImbalance: Double = 8.0,
    /** Écart toléré entre la part d'ATK des films et la moitié, puis pénalité par unité d'écart en plus. */
    val atkShareTolerance: Double = 0.05,
    val atkShareImbalance: Double = 100.0,
    val sagaValues: SagaValues = SagaValues(),
)

/**
 * Complète un deck avec les cartes du joueur : les cartes déjà présentes restent, les cases libres sont remplies pour obtenir la
 * meilleure note ([score]). Recherche par points de départ variés (mythique, saga, personne) puis échanges tant que la note
 * monte : très bon deck, sans garantie que ce soit le meilleur. Déterministe, sans hasard.
 */
object DeckBuilder {
    private const val PER_GROUP = 30
    private const val LINKED_WORKS_PER_PERSON = 3
    private const val SAGA_SEEDS = 15
    private const val PERSON_SEEDS = 12
    private const val MAX_PASSES = 6
    private const val EPSILON = 1e-9

    /** Vrai si le deck a des cases libres et que [owned] suffit à les remplir toutes. */
    fun canComplete(current: List<DeckCard>, owned: List<DeckCard>): Boolean {
        val layout = DeckRules.layout(current)
        if (layout.unplaced.isNotEmpty() || layout.filled == DeckStructure.SIZE) return false
        val used = current.mapTo(HashSet()) { it.id }
        val usable = owned.filter { card -> card.id !in used && DeckStructure.slots.any { DeckRules.accepts(it, card) } }
        val (mythics, plain) = usable.partition { it.isMythic }
        // Une seule mythique peut servir : celle qui entre dans le plus de cases
        val mythic = if (current.any { it.isMythic }) null else mythics.filter { !it.isPerson }.minByOrNull { it.cost }
        val candidates = if (mythic == null) plain else plain + mythic
        return listOf(false, true).all { isPerson ->
            val free = DeckStructure.slots.filterIndexed { i, slot -> layout.slots[i] == null && slot.isPerson == isPerson }
                .sortedBy { it.maxCost }
            // Plafonds emboîtés : la k-ième case libre exige au moins k cartes qui y entrent
            free.withIndex().all { (k, slot) -> candidates.count { DeckRules.accepts(slot, it) } > k }
        }
    }

    /** Les 12 cartes, celles de [current] comprises, ou null si [canComplete] refuse. */
    fun complete(current: List<BuilderCard>, owned: List<BuilderCard>, weights: BuilderWeights = BuilderWeights()): List<BuilderCard>? {
        if (!canComplete(current.map { it.card }, owned.map { it.card })) return null
        val used = current.mapTo(HashSet()) { it.id }
        // Rangées par id : le résultat ne dépend pas de l'ordre de lecture de la collection
        val pool = shortlist(current, owned.filter { it.id !in used }.sortedBy { it.id }, weights)
        val locked = current.size

        var best: List<BuilderCard>? = null
        var bestScore = Double.NEGATIVE_INFINITY
        for (seed in seeds(pool, weights)) {
            val deck = current.toMutableList()
            for (card in seed) if (deck.none { it.id == card.id } && fits(deck, card)) deck += card
            // Un point de départ qui empêcherait de remplir le reste est abandonné
            if (!canComplete(deck.map { it.card }, pool.map { it.card }) && deck.size < DeckStructure.SIZE) continue
            if (!fill(deck, pool, weights)) continue
            val score = improve(deck, locked, pool, weights)
            if (score > bestScore + EPSILON) {
                bestScore = score
                best = deck.toList()
            }
        }
        return best
    }

    /** Note d'un deck, même incomplet : stats des cartes, liens de casting, sagas, équilibre. */
    fun score(deck: List<BuilderCard>, weights: BuilderWeights = BuilderWeights()): Double {
        var total = 0.0
        var atk = 0
        var pv = 0
        var actors = 0
        var directors = 0
        for (card in deck) {
            total += strength(card, weights)
            if (card.card.isPerson) {
                if (card.isDirector) directors++ else actors++
                for (film in deck) if (!film.card.isPerson && film.id in card.linkedWorks) total += card.bonus * weights.linkChance
            } else {
                atk += card.atk
                pv += card.pv
                total += sagaValue(card, deck, weights)
            }
        }
        val half = DeckStructure.PERSON_MAX_COSTS.size / 2
        total -= (maxOf(actors, directors) - half).coerceAtLeast(0) * weights.roleImbalance
        if (atk + pv > 0) {
            val gap = abs(atk.toDouble() / (atk + pv) - 0.5) - weights.atkShareTolerance
            total -= gap.coerceAtLeast(0.0) * weights.atkShareImbalance
        }
        return total
    }

    private fun strength(card: BuilderCard, weights: BuilderWeights): Double {
        val stats = if (card.card.isPerson) card.bonus * weights.personReach else (card.atk + card.pv).toDouble()
        return if (card.card.isMythic) stats + weights.mythicAbility else stats
    }

    /** Ce que [card] gagne grâce aux autres films de sa saga présents dans [deck]. */
    private fun sagaValue(card: BuilderCard, deck: List<BuilderCard>, weights: BuilderWeights): Double {
        val saga = card.sagaId ?: return 0.0
        val partners = deck.count { it.sagaId == saga && it.id != card.id }.coerceAtMost(weights.sagaValues.maxPartners)
        if (partners == 0) return 0.0
        val cost = card.card.cost
        val chance = if (cost >= weights.expensiveSagaCost) weights.expensiveSagaChance else weights.sagaChance
        return partners * (weights.sagaValues.atkFor(cost) + weights.sagaValues.pvFor(cost)) * chance
    }

    private fun fits(deck: List<BuilderCard>, card: BuilderCard): Boolean = DeckRules.addError(deck.map { it.card }, card.card) == null

    /** Remplit les cases libres, de la plus petite à la plus grande, avec la carte qui fait le plus monter la note. */
    private fun fill(deck: MutableList<BuilderCard>, pool: List<BuilderCard>, weights: BuilderWeights): Boolean {
        while (deck.size < DeckStructure.SIZE) {
            val cards = deck.map { it.card }
            val layout = DeckRules.layout(cards)
            val slot = DeckStructure.slots.filterIndexed { i, _ -> layout.slots[i] == null }
                .sortedBy { it.maxCost }
                .firstOrNull() ?: return false
            var choice: BuilderCard? = null
            var choiceScore = Double.NEGATIVE_INFINITY
            for (card in pool) {
                if (!DeckRules.accepts(slot, card.card) || DeckRules.addError(cards, card.card) != null) continue
                deck += card
                val score = score(deck, weights)
                deck.removeAt(deck.lastIndex)
                if (score > choiceScore + EPSILON) {
                    choice = card
                    choiceScore = score
                }
            }
            deck += choice ?: return false
        }
        return true
    }

    /** Échange les cartes ajoutées (jamais les [locked] premières) tant que la note monte ; renvoie la note finale. */
    private fun improve(deck: MutableList<BuilderCard>, locked: Int, pool: List<BuilderCard>, weights: BuilderWeights): Double {
        var current = score(deck, weights)
        repeat(MAX_PASSES) {
            var changed = false
            for (i in locked until deck.size) {
                for (card in pool) {
                    if (deck.any { it.id == card.id }) continue
                    val out = deck[i]
                    deck[i] = card
                    val score = score(deck, weights)
                    // La structure n'est vérifiée que pour un échange qui vaut la peine
                    if (score > current + EPSILON && DeckRules.layout(deck.map { it.card }).isComplete) {
                        current = score
                        changed = true
                    } else {
                        deck[i] = out
                    }
                }
            }
            if (!changed) return current
        }
        return current
    }

    /** Les cartes qui valent d'être essayées : les plus fortes de chaque case, puis les partenaires de casting et de saga. */
    private fun shortlist(current: List<BuilderCard>, available: List<BuilderCard>, weights: BuilderWeights): List<BuilderCard> {
        val byStrength = available.sortedByDescending { strength(it, weights) }
        val byId = available.associateBy { it.id }
        val kept = LinkedHashMap<Int, BuilderCard>()
        fun keep(cards: Iterable<BuilderCard>) = cards.forEach { kept[it.id] = it }

        byStrength.groupBy { listOf(it.card.isPerson, it.card.cost, it.card.isMythic, it.isDirector) }
            .values.forEach { keep(it.take(PER_GROUP)) }
        // Personnes liées aux films déjà choisis, et films liés aux personnes
        val currentIds = current.mapTo(HashSet()) { it.id }
        keep(byStrength.filter { person -> person.linkedWorks.any { it in currentIds } }.take(PER_GROUP))
        current.forEach { person -> keep(person.linkedWorks.mapNotNull { byId[it] }) }
        kept.values.filter { it.card.isPerson }.forEach { person ->
            keep(person.linkedWorks.mapNotNull { byId[it] }.sortedByDescending { strength(it, weights) }.take(LINKED_WORKS_PER_PERSON))
        }
        val currentSagas = current.mapNotNullTo(HashSet()) { it.sagaId }
        keep(byStrength.filter { it.sagaId in currentSagas && it.sagaId != null })
        bestSagas(byStrength, weights).forEach { keep(it) }
        return kept.values.sortedBy { it.id }
    }

    /** Les sagas les plus prometteuses : deux ou trois films chacune. [cards] est rangé du plus fort au plus faible. */
    private fun bestSagas(cards: List<BuilderCard>, weights: BuilderWeights): List<List<BuilderCard>> =
        cards.filter { it.sagaId != null && !it.card.isMythic }
            .groupBy { it.sagaId }.values
            .filter { it.size >= 2 }
            .map { it.take(weights.sagaValues.maxPartners + 1) }
            .sortedByDescending { saga -> saga.sumOf { strength(it, weights) + sagaValue(it, saga, weights) } / saga.size }
            .take(SAGA_SEEDS)

    /** Points de départ de la recherche : rien, chaque mythique, les meilleures sagas et les personnes les plus liées. */
    private fun seeds(pool: List<BuilderCard>, weights: BuilderWeights): List<List<BuilderCard>> {
        val byId = pool.associateBy { it.id }
        val strongest = pool.sortedByDescending { strength(it, weights) }
        val persons = pool.filter { it.card.isPerson }
            .sortedByDescending { person -> strength(person, weights) + person.linkedWorks.count { it in byId } * person.bonus * weights.linkChance }
            .take(PERSON_SEEDS)
        return buildList {
            add(emptyList())
            pool.filter { it.card.isMythic }.forEach { add(listOf(it)) }
            bestSagas(strongest, weights).forEach { add(it) }
            persons.forEach { add(listOf(it)) }
        }
    }
}
