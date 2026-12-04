package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** Tirage uniforme parmi les poses légales restantes et l'option « s'arrêter » ; le plan est légal par construction. */
object RandomAi : BattleAi {
    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val hand = view.hand.toMutableList()
        val rooms = view.rooms.size
        val seated = IntArray(rooms) { view.rooms[it].mine.size }
        val films = IntArray(rooms) { r -> view.rooms[r].mine.count { it.card.def is FilmDef } }
        val played = IntArray(rooms)
        var energy = view.energy
        val placements = ArrayList<PlaceCard>()

        fun cost(card: CardInstance, r: Int) = RoomRules.playCost(view.rooms[r].effect, card.def, view.turn, view.config)
        // Une salle fermée (Porte fermée) n'accepte rien
        fun allowed(card: CardInstance, r: Int) = !view.rooms[r].locked && cost(card, r) <= energy &&
            !RoomRules.forbids(view.rooms[r].effect, card.def, played[r], view.config) &&
            RoomRules.canSeat(view.rooms[r].effect, seated[r], films[r], card.def, view.config)

        while (true) {
            val legal = ArrayList<Pair<Int, Int>>()
            for (ci in hand.indices) for (r in 0 until rooms) if (allowed(hand[ci], r)) legal += ci to r
            val pick = random.nextInt(legal.size + 1)
            if (pick == legal.size) break // option « s'arrêter »
            val (ci, r) = legal[pick]
            val card = hand[ci]
            placements += PlaceCard(card.instanceId, r)
            energy -= cost(card, r)
            seated[r]++
            played[r]++
            if (card.def is FilmDef) films[r]++
            hand.removeAt(ci)
        }
        return TurnPlan(placements)
    }
}
