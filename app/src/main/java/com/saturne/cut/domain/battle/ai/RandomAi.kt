package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** Tirage uniforme parmi les poses légales restantes et l'option « s'arrêter » ; le plan est légal par construction. */
object RandomAi : BattleAi {
    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val hand = view.hand.toMutableList()
        val limit = view.config.seatsPerSide
        // Une salle fermée (Porte fermée) compte comme pleine
        val seats = IntArray(view.rooms.size) { if (view.rooms[it].locked) limit else view.rooms[it].mine.size }
        var energy = view.energy
        val placements = ArrayList<PlaceCard>()
        while (true) {
            var legal = 0
            for (c in hand) if (c.def.cost <= energy) for (s in seats) if (s < limit) legal++
            val pick = random.nextInt(legal + 1)
            if (pick == legal) break // option « s'arrêter »
            var k = 0
            var done = false
            for (ci in hand.indices) {
                if (hand[ci].def.cost > energy) continue
                for (r in seats.indices) {
                    if (seats[r] >= limit) continue
                    if (k++ == pick) {
                        val card = hand.removeAt(ci)
                        placements += PlaceCard(card.instanceId, r)
                        energy -= card.def.cost
                        seats[r]++
                        done = true
                    }
                    if (done) break
                }
                if (done) break
            }
        }
        return TurnPlan(placements)
    }
}
