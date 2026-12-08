package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** Paramètres de l'IA gloutonne. */
data class GreedyAiConfig(
    /** Une personne n'est jouable que si une salle a au moins ce nombre de films alliés vivants. */
    val minAlliedFilmsForPerson: Int = 1,
    /** Au dernier tour, toutes les personnes deviennent jouables (le bonus ne se rejouera plus). */
    val dumpPersonsOnLastTurn: Boolean = true,
)

/**
 * IA gloutonne : choisit le sous-ensemble de la main qui dépense le plus d'énergie (énumération par masque de bits),
 * pose les films dans la salle de plus faible marge de PV, les personnes dans la salle aux plus nombreux films alliés.
 * Départage : somme des carrés des coûts (privilégie les grosses cartes), puis hasard.
 */
class GreedyAi(private val config: GreedyAiConfig = GreedyAiConfig()) : BattleAi {
    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val eligible = view.hand.filter { isPlayable(it, view) }.take(MAX_SUBSET_CARDS)
        val mask = bestMask(eligible, view.energy, random)
        if (mask == 0) return TurnPlan.EMPTY

        val chosen = eligible.filterIndexed { i, _ -> mask and (1 shl i) != 0 }
        val rooms = view.rooms.size
        val seated = IntArray(rooms) { view.rooms[it].mine.size }
        val seatedFilms = IntArray(rooms) { r -> view.rooms[r].mine.count { it.card.def is FilmDef } }
        val played = IntArray(rooms)
        val margin = IntArray(rooms) { livePv(view.rooms[it].mine) - livePv(view.rooms[it].theirs) }
        val films = IntArray(rooms) { r -> view.rooms[r].mine.count { it.alive() } }
        val placements = ArrayList<PlaceCard>()

        // Une salle fermée (Porte fermée) n'accepte rien
        fun allowed(def: CardDef, r: Int) = !view.rooms[r].locked &&
            !RoomRules.forbids(view.rooms[r].effect, def, played[r], view.config) &&
            RoomRules.canSeat(view.rooms[r].effect, seated[r], seatedFilms[r], def, view.config)

        for (c in chosen.filter { it.def is FilmDef }.sortedByDescending { it.def.cost }) {
            val r = argBest(rooms, { allowed(c.def, it) }) { -margin[it] }
            if (r < 0) continue
            placements += PlaceCard(c.instanceId, r)
            seated[r]++
            seatedFilms[r]++
            played[r]++
            margin[r] += (c.def as FilmDef).pv
            films[r]++
        }
        for (c in chosen.filter { it.def is PersonDef }) {
            val r = argBest(rooms, { allowed(c.def, it) }) { films[it] }
            if (r < 0) continue
            placements += PlaceCard(c.instanceId, r)
            seated[r]++
            played[r]++
        }
        return TurnPlan(placements)
    }

    private fun isPlayable(c: CardInstance, view: PlayerView): Boolean {
        if (c.def.cost > view.energy) return false
        if (c.def is FilmDef) return true
        if (config.dumpPersonsOnLastTurn && view.config.isLastTurn(view.turn)) return true
        return view.rooms.any { r -> r.mine.count { it.alive() } >= config.minAlliedFilmsForPerson }
    }

    /** Masque du sous-ensemble dépensant le plus d'énergie sans la dépasser. */
    private fun bestMask(cards: List<CardInstance>, energy: Int, random: Random): Int {
        var best = 0
        var bestCost = 0
        var bestSquares = 0
        var ties = 1
        for (mask in 1 until (1 shl cards.size)) {
            var cost = 0
            var squares = 0
            for (i in cards.indices) if (mask and (1 shl i) != 0) {
                val c = cards[i].def.cost
                cost += c
                squares += c * c
            }
            if (cost > energy) continue
            val better = cost > bestCost || (cost == bestCost && squares > bestSquares)
            if (better) {
                best = mask; bestCost = cost; bestSquares = squares; ties = 1
            } else if (best != 0 && cost == bestCost && squares == bestSquares) {
                ties++
                if (random.nextInt(ties) == 0) best = mask
            }
        }
        return best
    }

    private inline fun argBest(n: Int, allowed: (Int) -> Boolean, score: (Int) -> Int): Int {
        var best = -1
        var bestScore = Int.MIN_VALUE
        for (i in 0 until n) if (allowed(i) && score(i) > bestScore) { best = i; bestScore = score(i) }
        return best
    }

    private fun SeatedCard.alive() = !flopped && card.def is FilmDef

    private fun livePv(seats: List<SeatedCard>): Int =
        seats.sumOf { if (it.alive()) ((it.card.def as FilmDef).pv - it.damage).coerceAtLeast(0) else 0 }

    private companion object {
        const val MAX_SUBSET_CARDS = 12
    }
}
