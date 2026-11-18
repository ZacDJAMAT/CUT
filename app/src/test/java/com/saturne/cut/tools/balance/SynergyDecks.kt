package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.model.CardDef
import kotlin.random.Random

/** Un deck avec des synergies et son jumeau sans synergie, de même courbe de coûts et même composition. */
class SynergyDeckPair(val synergy: List<CardDef>, val baseline: List<CardDef>)

/**
 * Construit des paires de decks qui ne diffèrent, en espérance, que par leurs synergies (CineClap/02-regles/regles-combat.md
 * section 5) : des sagas (films de même saga dans le même deck) et des liens de casting (une personne et un film réellement liés).
 * Les autres cartes sont tirées parmi les films sans saga, pour qu'aucune synergie ne s'ajoute par hasard.
 * Le gabarit tiré est modifié : les cartes de synergie y imposent leur coût. Les deux decks gardent la même courbe.
 */
class SynergyDecks(private val pool: BalancePool) {
    private val sagas: List<List<PoolCard>> = pool.cards
        .filter { !it.isPerson && it.film!!.sagaId != null }
        .groupBy { it.film!!.sagaId }
        .values.filter { it.size >= 2 }
        .sortedBy { it.first().dbId }

    private val plainFilms: Map<Int, IntArray> = bucket { !it.isPerson && it.film!!.sagaId == null }
    private val persons: Map<Int, IntArray> = bucket { it.isPerson }

    /** Personnes liées à au moins un film sans saga du pool, avec ces films (index de pool). */
    private val linked: List<Pair<PoolCard, List<PoolCard>>> = pool.cards.filter { it.isPerson }.mapNotNull { person ->
        val works = person.actor!!.castingLinks
            .mapNotNull { pool.indexOfOrNull(it) }
            .map { pool.cards[it] }
            .filter { !it.isPerson && it.film!!.sagaId == null }
            .sortedBy { it.dbId }
        if (works.isEmpty()) null else person to works
    }

    private fun bucket(accepts: (PoolCard) -> Boolean): Map<Int, IntArray> =
        pool.cards.filter(accepts).groupBy { it.cost }.mapValues { (_, cards) -> cards.map { it.index }.toIntArray() }

    /**
     * [sagaSizes] : taille de chaque saga du deck (par exemple `[2]` pour une paire, `[3, 2]` pour un trio et une paire) ;
     * seuls les films de coût au moins [minSagaCost] en font partie. [links] : nombre de personnes liées à un film du deck.
     */
    fun build(template: DeckTemplate, rng: Random, sagaSizes: List<Int> = emptyList(), links: Int = 0, minSagaCost: Int = 1): SynergyDeckPair {
        val filmCosts = template.filmCosts.toMutableList()
        val personSlots = (template.actorCosts.map { true to it } + template.directorCosts.map { false to it }).toMutableList()
        val freeFilms = filmCosts.indices.shuffled(rng).toMutableList()
        val freePersons = personSlots.indices.shuffled(rng).toMutableList()
        val forcedFilms = HashMap<Int, PoolCard>()
        val forcedPersons = HashMap<Int, PoolCard>()

        val usedSagas = HashSet<Int>()
        for (size in sagaSizes) {
            val candidates = sagas.indices.filter { it !in usedSagas && sagas[it].count { c -> c.cost >= minSagaCost } >= size }
            check(candidates.isNotEmpty()) { "aucune saga de $size films de coût >= $minSagaCost" }
            val chosen = candidates[rng.nextInt(candidates.size)]
            usedSagas += chosen
            for (member in sagas[chosen].filter { it.cost >= minSagaCost }.shuffled(rng).take(size)) {
                val slot = freeFilms.removeLast()
                filmCosts[slot] = member.cost
                forcedFilms[slot] = member
            }
        }
        val usedPersons = HashSet<Int>()
        repeat(links) {
            var picked = false
            repeat(MAX_TRIES) {
                if (picked) return@repeat
                val (person, works) = linked[rng.nextInt(linked.size)]
                val film = works[rng.nextInt(works.size)]
                if (person.index in usedPersons || forcedFilms.values.any { it.index == film.index }) return@repeat
                usedPersons += person.index
                val personSlot = freePersons.removeLast()
                val filmSlot = freeFilms.removeLast()
                personSlots[personSlot] = personSlots[personSlot].first to person.cost
                filmCosts[filmSlot] = film.cost
                forcedPersons[personSlot] = person
                forcedFilms[filmSlot] = film
                picked = true
            }
            check(picked) { "aucun lien de casting disponible" }
        }

        fun fill(withSynergies: Boolean): List<CardDef> {
            val used = HashSet<Int>()
            val deck = ArrayList<CardDef>(DeckTemplate.DECK_SIZE)
            fun pick(from: Map<Int, IntArray>, cost: Int): PoolCard {
                val bucket = from.getValue(cost)
                repeat(MAX_TRIES) {
                    val i = bucket[rng.nextInt(bucket.size)]
                    if (used.add(i)) return pool.cards[i]
                }
                error("aucune carte de coût $cost")
            }
            if (withSynergies) {
                for (card in forcedFilms.values) { used += card.index; deck += card.film!! }
                for ((slot, card) in forcedPersons) { used += card.index; deck += if (personSlots[slot].first) card.actor!! else card.director!! }
            }
            for (slot in filmCosts.indices) if (!withSynergies || slot !in forcedFilms) deck += pick(plainFilms, filmCosts[slot]).film!!
            for (slot in personSlots.indices) if (!withSynergies || slot !in forcedPersons) {
                val (actor, cost) = personSlots[slot]
                val card = pick(persons, cost)
                deck += if (actor) card.actor!! else card.director!!
            }
            return deck
        }
        return SynergyDeckPair(fill(true), fill(false))
    }

    private companion object {
        const val MAX_TRIES = 200
    }
}
