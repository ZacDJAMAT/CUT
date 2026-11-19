package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.stats.StatShape
import kotlin.random.Random

/**
 * Courbe et composition d'un deck de 12 cartes : coût de chaque film/série, de chaque acteur et de chaque réalisateur.
 * Deux decks remplis à partir du même gabarit ont la même courbe de coûts et la même composition (draft.md : paires de même coût).
 */
data class DeckTemplate(val filmCosts: List<Int>, val actorCosts: List<Int>, val directorCosts: List<Int>) {
    init {
        require(filmCosts.size + actorCosts.size + directorCosts.size == DECK_SIZE) { "un deck compte $DECK_SIZE cartes" }
    }

    val persons: Int get() = actorCosts.size + directorCosts.size

    /** Même courbe, acteurs et réalisateurs échangés (deck « réalisateurs » contre deck « acteurs »). */
    fun allActors(): DeckTemplate = copy(actorCosts = actorCosts + directorCosts, directorCosts = emptyList())
    fun allDirectors(): DeckTemplate = copy(actorCosts = emptyList(), directorCosts = actorCosts + directorCosts)

    companion object {
        const val DECK_SIZE = 12

        /** Nombre de personnes d'un deck (composition-decks.md, décision du 2026-11-17). */
        const val PERSONS = 4
    }
}

/**
 * Tire des gabarits de deck. [maxCost] plafonne les coûts (palier) ; [persons] : nombres de personnes possibles
 * (composition-decks.md : 4 depuis le 2026-11-17) ; [naturalCurve] : coûts tirés comme des cartes de la base
 * (beaucoup de coûts 1 et 2), sinon coût uniforme de 1 à [maxCost].
 */
data class TemplateSource(
    val label: String,
    val maxCost: Int,
    val naturalCurve: Boolean,
    val persons: List<Int> = listOf(DeckTemplate.PERSONS),
) {
    fun draw(pool: BalancePool, random: Random): DeckTemplate {
        val n = persons[random.nextInt(persons.size)]
        val directors = n / 2
        fun costs(person: Boolean, count: Int): List<Int> {
            val natural = if (naturalCurve) pool.costsOf(person, maxCost) else null
            return List(count) { natural?.let { it[random.nextInt(it.size)] } ?: (1 + random.nextInt(maxCost)) }.sorted()
        }
        return DeckTemplate(costs(false, DeckTemplate.DECK_SIZE - n), costs(true, n - directors), costs(true, directors))
    }
}

/** Style de remplissage d'un gabarit : quelles cartes sont choisies à coût donné. */
enum class DeckStyle(val label: String) {
    ANY("au hasard"),
    TANK("tanks"),
    BALANCED("équilibrés"),
    GLASS("canons de verre"),
    HIGH_BAND("haut de bande"),
    LOW_BAND("bas de bande");

    /** Les styles de profil ne concernent que les films ; les styles de bande s'appliquent aussi aux personnes. */
    fun accepts(card: PoolCard): Boolean = when (this) {
        ANY -> true
        TANK -> card.isPerson || card.shape == StatShape.TANK
        BALANCED -> card.isPerson || card.shape == StatShape.BALANCED
        GLASS -> card.isPerson || card.shape == StatShape.GLASS_CANNON
        HIGH_BAND -> card.bandTercile == 2
        LOW_BAND -> card.bandTercile == 0
    }
}

/** Remplit des gabarits avec des cartes du pool (une copie par carte). Sans état mutable partagé : utilisable en parallèle. */
class DeckFiller(private val pool: BalancePool) {
    /** Index de pool par (style, personne ou film, coût). */
    private val buckets: Map<Triple<DeckStyle, Boolean, Int>, IntArray> = buildMap {
        for (style in DeckStyle.entries) for (person in listOf(false, true)) for (cost in 1..MAX_COST) {
            put(Triple(style, person, cost), pool.cards.filter { it.isPerson == person && it.cost == cost && style.accepts(it) }.map { it.index }.toIntArray())
        }
    }

    /** Deck rempli et nombre de cartes prises hors du style faute de candidates. */
    class Filled(val deck: List<CardDef>, val fallbacks: Int)

    fun fill(template: DeckTemplate, style: DeckStyle, random: Random): Filled {
        val used = HashSet<Int>()
        var fallbacks = 0
        fun pick(person: Boolean, cost: Int): PoolCard {
            val preferred = buckets.getValue(Triple(style, person, cost))
            val any = buckets.getValue(Triple(DeckStyle.ANY, person, cost))
            for (bucket in listOf(preferred, any)) {
                if (bucket.isEmpty()) continue
                repeat(MAX_TRIES) {
                    val i = bucket[random.nextInt(bucket.size)]
                    if (used.add(i)) {
                        if (bucket !== preferred) fallbacks++
                        return pool.cards[i]
                    }
                }
            }
            error("aucune carte de coût $cost (personne = $person)")
        }
        val deck = ArrayList<CardDef>(DeckTemplate.DECK_SIZE)
        for (c in template.filmCosts) deck += pick(false, c).film!!
        for (c in template.actorCosts) deck += pick(true, c).actor!!
        for (c in template.directorCosts) deck += pick(true, c).director!!
        return Filled(deck, fallbacks)
    }

    private companion object {
        const val MAX_COST = 5
        const val MAX_TRIES = 64
    }
}
