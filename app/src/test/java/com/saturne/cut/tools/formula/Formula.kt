package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import java.io.File
import kotlin.math.roundToInt

/**
 * Outil d'analyse (hors moteur) : paramètres de CineClap/03-stats/calcul-stats.md.
 * Tout est modifiable pour les analyses de sensibilité.
 */
data class FormulaParams(
    val k: Double = 10.0,
    val efficiency: Double = 0.6,
    val variation: Double = 0.15,
    /** Bornes de notoriété des coûts 1 à 5 (section 1). */
    val bandBounds: DoubleArray = doubleArrayOf(0.0, 28.75, 72.5, 92.5, 98.75, 100.0),
    /** Combats subis P selon le coût (section 2), indexé par coût (0 inutilisé). */
    val combatsByCost: IntArray = intArrayOf(0, 4, 4, 4, 3, 2),
    val shareSlope: Double = 0.3,
    val shareMin: Double = 0.2,
    val shareMax: Double = 0.8,
    val bayesM: Double = 500.0,
    val bayesC: Double = 6.5,
    val actorBonus: IntArray = intArrayOf(1, 2, 2, 3, 4),
    val directorBonus: IntArray = intArrayOf(2, 3, 4, 6, 8),
    /** Multiplicateur d'expérience sur la table des personnes (1.0 = bible). */
    val personScale: Double = 1.0,
    /** Multiplicateur de valeur par coût (1.0 = bible), indexé par coût. */
    val valueScale: DoubleArray = doubleArrayOf(1.0, 1.0, 1.0, 1.0, 1.0, 1.0),
    /** Multiplicateur d'expérience des personnes de coût 4 et 5. */
    val personHighCostScale: Double = 1.0,
    /** Multiplicateur d'expérience des acteurs seuls. */
    val actorScale: Double = 1.0,
) {
    val maxCost: Int get() = bandBounds.size - 1
}

/** Une ligne exportée de la base `cut_database.db` (mythiques exclus). */
data class RawCard(
    val dbId: Int, val mediaType: Int, val rarityId: Int,
    val notoriety: Double, val voteAverage: Double, val voteCount: Double,
) {
    val isPerson: Boolean get() = mediaType == 2
}

/** Métadonnées d'analyse d'une carte (profil : 0 tank, 1 équilibré, 2 canon, -1 personne). */
data class CardMeta(
    val cost: Int, val isFilm: Boolean, val profile: Int, val share: Double, val uTercile: Int,
    val rarity: Int, val atk: Int, val pv: Int, val bonusActor: Int, val bonusDirector: Int, val u: Double,
)

object StatCalculator {
    fun costOf(notoriety: Double, p: FormulaParams): Int {
        for (c in 1..p.maxCost) if (notoriety < p.bandBounds[c] || c == p.maxCost) return c
        return p.maxCost
    }

    fun positionInBand(notoriety: Double, cost: Int, p: FormulaParams): Double {
        val lo = p.bandBounds[cost - 1]
        val hi = p.bandBounds[cost]
        return ((notoriety - lo) / (hi - lo)).coerceIn(0.0, 1.0)
    }

    fun value(cost: Int, u: Double, p: FormulaParams): Double =
        p.k * cost * p.valueScale[cost] * ((1 - p.variation) + 2 * p.variation * u)

    /** (ATK, PV) pour une part d'ATK [share] (section 3). */
    fun stats(cost: Int, u: Double, share: Double, p: FormulaParams): Pair<Int, Int> {
        val v = value(cost, u, p)
        val atk = (share * v / (p.efficiency * p.combatsByCost[cost])).roundToInt().coerceAtLeast(0)
        val pv = ((1 - share) * v).roundToInt().coerceAtLeast(1)
        return atk to pv
    }

    fun personBonus(table: IntArray, cost: Int, u: Double, p: FormulaParams, extra: Double = 1.0): Int {
        val base = table[cost - 1] * (p.k / 10.0) * p.personScale * extra * (if (cost >= 4) p.personHighCostScale else 1.0)
        return (base * ((1 - p.variation) + 2 * p.variation * u)).roundToInt().coerceAtLeast(1)
    }

    fun shareOf(popPercentile: Double, qualPercentile: Double, p: FormulaParams): Double =
        (0.5 + p.shareSlope * (popPercentile - qualPercentile)).coerceIn(p.shareMin, p.shareMax)

    fun profileOf(share: Double): Int = if (share < 0.4) 0 else if (share > 0.6) 2 else 1

    /** Percentiles (0..1) des valeurs, ex aequo au rang moyen. */
    fun percentiles(values: DoubleArray): DoubleArray {
        val n = values.size
        if (n == 1) return doubleArrayOf(0.5)
        val order = values.indices.sortedBy { values[it] }
        val out = DoubleArray(n)
        var i = 0
        while (i < n) {
            var j = i
            while (j + 1 < n && values[order[j + 1]] == values[order[i]]) j++
            val avg = (i + j) / 2.0 / (n - 1)
            for (t in i..j) out[order[t]] = avg
            i = j + 1
        }
        return out
    }
}

/**
 * Catalogue de cartes calculé depuis la base réelle. Les films ont un [FilmDef] ; chaque personne a deux
 * définitions (acteur / réalisateur) car la base ne distingue pas les deux.
 */
class Catalog(val raws: List<RawCard>, val params: FormulaParams) {
    val metas: Array<CardMeta>
    val films: Array<FilmDef?>
    val actors: Array<PersonDef?>
    val directors: Array<PersonDef?>

    init {
        val n = raws.size
        val cost = IntArray(n) { StatCalculator.costOf(raws[it].notoriety, params) }
        val pop = DoubleArray(n)
        val qual = DoubleArray(n)
        for (c in 1..params.maxCost) {
            val idx = raws.indices.filter { !raws[it].isPerson && cost[it] == c }
            if (idx.isEmpty()) continue
            val pops = StatCalculator.percentiles(DoubleArray(idx.size) { raws[idx[it]].voteCount })
            val quals = StatCalculator.percentiles(DoubleArray(idx.size) { bayes(raws[idx[it]]) })
            idx.forEachIndexed { k, i -> pop[i] = pops[k]; qual[i] = quals[k] }
        }
        films = arrayOfNulls(n); actors = arrayOfNulls(n); directors = arrayOfNulls(n)
        metas = Array(n) { i ->
            val r = raws[i]
            val c = cost[i]
            val u = StatCalculator.positionInBand(r.notoriety, c, params)
            val ut = if (u < 1.0 / 3) 0 else if (u < 2.0 / 3) 1 else 2
            val rarity = CardRarity.entries[r.rarityId - 1]
            if (!r.isPerson) {
                val s = StatCalculator.shareOf(pop[i], qual[i], params)
                val (atk, pv) = StatCalculator.stats(c, u, s, params)
                films[i] = FilmDef("f$i", "f$i", rarity, c, if (r.mediaType == 0) CardKind.MOVIE else CardKind.SERIES, atk, pv)
                CardMeta(c, true, StatCalculator.profileOf(s), s, ut, r.rarityId, atk, pv, 0, 0, u)
            } else {
                val ba = StatCalculator.personBonus(params.actorBonus, c, u, params, params.actorScale)
                val bd = StatCalculator.personBonus(params.directorBonus, c, u, params)
                actors[i] = PersonDef("a$i", "a$i", rarity, c, CardKind.ACTOR, ba)
                directors[i] = PersonDef("d$i", "d$i", rarity, c, CardKind.DIRECTOR, bd)
                CardMeta(c, false, -1, 0.5, ut, r.rarityId, 0, 0, ba, bd, u)
            }
        }
    }

    private fun bayes(r: RawCard): Double {
        val v = r.voteCount
        return v / (v + params.bayesM) * r.voteAverage + params.bayesM / (v + params.bayesM) * params.bayesC
    }

    /** Index de pool d'une définition de ce catalogue. */
    fun indexOf(def: CardDef): Int = def.id.substring(1).toInt()

    companion object {
        /** Lit l'export CSV (id, media_type, rarity_id, notoriety, vote_average, vote_count). */
        fun loadCsv(file: File): List<RawCard> = file.readLines().filter { it.isNotBlank() }.map { line ->
            val f = line.split(',')
            RawCard(
                f[0].toInt(), f[1].toInt(), f[2].toInt(), f[3].toDouble(),
                f[4].toDoubleOrNull() ?: 0.0, f[5].toDoubleOrNull() ?: 0.0,
            )
        }
    }
}
