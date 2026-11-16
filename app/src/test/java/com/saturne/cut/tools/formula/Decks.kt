package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.model.CardDef
import kotlin.random.Random

/** Plafonds d'un palier (composition-decks.md, section Paliers). */
data class DeckSpec(
    val name: String,
    val maxCost: Int,
    val maxEpicPlus: Int,
    val maxLegendPlus: Int,
    /** true : coût tiré uniformément (1..maxCost) puis carte ; false : carte tirée uniformément dans la base. */
    val costUniform: Boolean,
    val personCounts: IntArray = intArrayOf(4, 6),
    /** Coût imposé à tous les films (decks « mono-coût »). */
    val fixedFilmCost: Int? = null,
    /** Coût maximal des personnes si l'on veut des personnes peu chères. */
    val maxPersonCost: Int? = null,
    /** Répartition acteurs / réalisateurs : true = tirage uniforme de 1 à n-1 réalisateurs, false = moitié-moitié. */
    val randomSplit: Boolean = false,
    /** Restreint le tirage à ces index de pool (analyse carte par carte). */
    val allowed: Set<Int>? = null,
)

/** Fabrique de decks de 12 cartes, une copie par carte. Déterministe via [Random]. */
class DeckFactory(private val catalog: Catalog, private val spec: DeckSpec) {
    private val filmsByCost = HashMap<Int, IntArray>()
    private val personsByCost = HashMap<Int, IntArray>()
    private val allFilms: IntArray
    private val allPersons: IntArray

    init {
        val ok = { i: Int -> spec.allowed?.contains(i) ?: true }
        val idx = catalog.metas.indices.filter(ok)
        fun list(film: Boolean, maxC: Int) = idx.filter { catalog.metas[it].isFilm == film && catalog.metas[it].cost <= maxC }
        val maxPersonCost = spec.maxPersonCost ?: spec.maxCost
        allFilms = list(true, spec.maxCost).toIntArray()
        allPersons = list(false, maxPersonCost).toIntArray()
        for (c in 1..spec.maxCost) {
            filmsByCost[c] = allFilms.filter { catalog.metas[it].cost == c }.toIntArray()
            personsByCost[c] = allPersons.filter { catalog.metas[it].cost == c }.toIntArray()
        }
    }

    fun generate(random: Random): List<CardDef> {
        val persons = spec.personCounts[random.nextInt(spec.personCounts.size)]
        val directors = if (spec.randomSplit) 1 + random.nextInt(persons - 1) else persons / 2
        val chosen = HashSet<Int>()
        var epic = 0
        var legend = 0
        fun accept(i: Int): Boolean {
            val r = catalog.metas[i].rarity
            if (i in chosen) return false
            if (r >= 3 && epic >= spec.maxEpicPlus) return false
            if (r >= 4 && legend >= spec.maxLegendPlus) return false
            chosen += i
            if (r >= 3) epic++
            if (r >= 4) legend++
            return true
        }
        fun pick(byCost: HashMap<Int, IntArray>, all: IntArray, maxC: Int, fixed: Int?): Int {
            while (true) {
                val i = when {
                    fixed != null -> byCost.getValue(fixed).let { it[random.nextInt(it.size)] }
                    spec.costUniform -> byCost.getValue(1 + random.nextInt(maxC)).let { it[random.nextInt(it.size)] }
                    else -> all[random.nextInt(all.size)]
                }
                if (accept(i)) return i
            }
        }
        val deck = ArrayList<CardDef>(12)
        val personCostMax = spec.maxPersonCost ?: spec.maxCost
        for (k in 0 until persons) {
            val i = pick(personsByCost, allPersons, personCostMax, null)
            deck += if (k < directors) catalog.directors[i]!! else catalog.actors[i]!!
        }
        repeat(12 - persons) { deck += catalog.films[pick(filmsByCost, allFilms, spec.maxCost, spec.fixedFilmCost)]!! }
        return deck
    }
}
