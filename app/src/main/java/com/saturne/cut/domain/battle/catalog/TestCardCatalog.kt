package com.saturne.cut.domain.battle.catalog

import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Profil de répartition ATK/PV d'un film. CineClap/03-stats/calcul-stats.md section 3. */
enum class StatProfile {
    TANK, BALANCED, GLASS_CANNON;

    companion object {
        /** Profil d'un film du catalogue de test (null pour une personne ou une carte inconnue). */
        fun profileOf(def: CardDef): StatProfile? = when (def.id.firstOrNull()) {
            'T' -> TANK
            'E' -> BALANCED
            'C' -> GLASS_CANNON
            else -> null
        }.takeIf { def is FilmDef }
    }
}

/**
 * Cartes de test fixes (milieu de bande, sans variation de +-15 %). CineClap/03-stats/calcul-stats.md sections 3 et 5.
 * Ids : T1..T5 (tank), E1..E5 (équilibré), C1..C5 (canon de verre), A1..A5 (acteurs), R1..R5 (réalisateurs) ;
 * le chiffre est le coût.
 */
object TestCardCatalog {
    private val tank = listOf(1 to 8, 2 to 16, 3 to 24, 4 to 32, 8 to 40)
    private val balanced = listOf(2 to 5, 4 to 10, 6 to 15, 11 to 20, 21 to 25)
    private val glass = listOf(3 to 2, 7 to 4, 10 to 6, 18 to 8, 33 to 10)
    private val actorBonus = listOf(1, 2, 2, 3, 4)
    private val directorBonus = listOf(2, 3, 4, 6, 8)

    /** Liens de casting réels fictifs : id de personne -> ids de films. */
    private val links = mapOf(
        "A2" to setOf("E2", "C3"),
        "R3" to setOf("T3"),
        "A4" to setOf("E4"),
        "R5" to setOf("C5"),
    )

    private fun filmRarity(cost: Int) = if (cost <= 2) CardRarity.COMMON else CardRarity.RARE

    private fun personRarity(id: String, cost: Int) = when {
        id == "R5" -> CardRarity.EPIC
        cost <= 3 -> CardRarity.COMMON
        else -> CardRarity.RARE
    }

    private fun films(prefix: String, table: List<Pair<Int, Int>>, label: String) =
        table.mapIndexed { i, (atk, pv) ->
            val cost = i + 1
            FilmDef("$prefix$cost", "$label $cost", filmRarity(cost), cost, CardKind.MOVIE, atk, pv)
        }

    private fun persons(prefix: String, bonuses: List<Int>, kind: CardKind, label: String) =
        bonuses.mapIndexed { i, bonus ->
            val cost = i + 1
            val id = "$prefix$cost"
            PersonDef(id, "$label $cost", personRarity(id, cost), cost, kind, bonus, links[id].orEmpty())
        }

    val all: List<CardDef> =
        films("T", tank, "Tank") + films("E", balanced, "Équilibré") + films("C", glass, "Canon") +
            persons("A", actorBonus, CardKind.ACTOR, "Acteur") +
            persons("R", directorBonus, CardKind.DIRECTOR, "Réalisateur")

    private val byId = all.associateBy { it.id }

    fun card(id: String): CardDef = requireNotNull(byId[id]) { "carte de test inconnue : $id" }

    fun film(id: String): FilmDef = card(id) as FilmDef
}

/** Decks de test de 12 cartes. CineClap/02-regles/composition-decks.md. */
object TestDecks {
    private fun deck(vararg ids: String) = ids.map { TestCardCatalog.card(it) }

    /** Deck scripté du palier 1 : coûts 1 à 3, communes et rares, 4 personnes. */
    val PALIER_1 = deck("T1", "E1", "C1", "T2", "E2", "C2", "E3", "C3", "A1", "R1", "A2", "R3")

    /** Courbe complète jusqu'au coût 5 (une épique). */
    val FULL_CURVE = deck("T1", "C1", "E2", "T2", "C3", "E4", "T4", "C5", "A2", "R2", "A4", "R5")
}
