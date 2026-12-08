package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/**
 * Tous les coups qu'un joueur peut faire ce tour-ci : déplacements, cartes jouées ou gardées en main, salle de chacune,
 * flop remplacé (Doublure) et choix de Bandersnatch. La légalité est jugée par [MoveValidator], jamais recopiée ici.
 * [maxPlans] et [maxPerSubset] bornent le nombre de coups : au-delà, les moins dépensiers sont laissés et les répartitions
 * d'un même groupe de cartes sont échantillonnées.
 */
internal class PlanSpace(
    private val view: PlayerView,
    private val state: BattleState,
    private val maxPlans: Int,
    private val maxPerSubset: Int,
) {
    /** Combinaisons de déplacements légales, la combinaison vide en premier (Cinéma Ambulant). */
    fun moveSets(): List<List<MoveCard>> {
        val movable = state.rooms.indices.flatMap { from ->
            state.rooms[from].seats(view.side)
                .filter { MoveValidator.canLeave(state, from, it, view.config) }
                .map { from to it.card.instanceId }
        }
        val out = ArrayList<List<MoveCard>>()
        fun rec(k: Int, moves: List<MoveCard>) {
            if (k == movable.size) {
                out += moves
                return
            }
            rec(k + 1, moves)
            val (from, id) = movable[k]
            for (to in state.rooms.indices) {
                if (to == from) continue
                val next = moves + MoveCard(id, to)
                if (isLegal(TurnPlan(emptyList(), moves = next))) rec(k + 1, next)
            }
        }
        rec(0, emptyList())
        return out
    }

    /** Coups faisant les déplacements [moves] ; le premier ne pose rien. */
    fun plans(moves: List<MoveCard>, random: Random): List<TurnPlan> {
        val out = ArrayList<TurnPlan>()
        out += TurnPlan(emptyList(), moves = moves)
        // Films avant personnes : l'ordre des poses fixe l'ordre des sièges
        val hand = view.hand.sortedWith(compareBy<CardInstance>({ it.def is PersonDef }, { -it.def.cost }, { it.instanceId }))
            .take(MAX_HAND_BITS)
        for (subset in subsets(hand)) {
            for (placements in assignments(subset, moves, random)) {
                for (plan in withChoices(TurnPlan(placements, moves = moves), subset)) {
                    if (out.size >= maxPlans) return out
                    out += plan
                }
            }
        }
        return out
    }

    private fun isLegal(plan: TurnPlan) = MoveValidator.validate(state, view.side, plan, view.config) == null

    /** Groupes de cartes que l'énergie permet dans leur salle la moins chère, les plus chers d'abord. */
    private fun subsets(hand: List<CardInstance>): List<List<CardInstance>> {
        val cheapest = IntArray(hand.size) { i ->
            state.rooms.minOf { RoomRules.playCost(it.activeEffect, hand[i].def, view.turn, view.config) }
        }
        val found = ArrayList<IntArray>()
        for (mask in 1 until (1 shl hand.size)) {
            var cost = 0
            var printed = 0
            for (i in hand.indices) if (mask and (1 shl i) != 0) {
                cost += cheapest[i]
                printed += hand[i].def.cost
            }
            if (cost <= view.energy) found += intArrayOf(mask, printed)
        }
        found.sortWith(compareByDescending<IntArray> { it[1] }.thenBy { it[0] })
        return found.map { m -> hand.filterIndexed { i, _ -> m[0] and (1 shl i) != 0 } }
    }

    private fun assignments(cards: List<CardInstance>, moves: List<MoveCard>, random: Random): List<List<PlaceCard>> {
        val targets = targets()
        var combinations = 1L
        repeat(cards.size) { combinations = (combinations * targets.size).coerceAtMost(Long.MAX_VALUE / 64) }
        if (combinations > maxPerSubset * EXHAUSTIVE_FACTOR) return sampled(cards, moves, targets, random)
        val out = ArrayList<List<PlaceCard>>()
        val current = ArrayList<PlaceCard>(cards.size)
        fun rec(k: Int) {
            if (k == cards.size) {
                out += current.toList()
                return
            }
            for ((room, replaces) in targets) {
                current += PlaceCard(cards[k].instanceId, room, replaces)
                // Le moteur juge les poses dans l'ordre : un début refusé le restera
                if (isLegal(TurnPlan(current, moves = moves))) rec(k + 1)
                current.removeAt(current.lastIndex)
            }
        }
        rec(0)
        return if (out.size <= maxPerSubset) out else out.shuffled(random).take(maxPerSubset)
    }

    private fun sampled(
        cards: List<CardInstance>, moves: List<MoveCard>, targets: List<Pair<Int, Int?>>, random: Random,
    ): List<List<PlaceCard>> {
        val out = LinkedHashSet<List<PlaceCard>>()
        repeat(maxPerSubset) {
            val placements = cards.map { card ->
                val (room, replaces) = targets[random.nextInt(targets.size)]
                PlaceCard(card.instanceId, room, replaces)
            }
            if (isLegal(TurnPlan(placements, moves = moves))) out += placements
        }
        return out.toList()
    }

    /** Destinations d'une pose : chaque salle, et chaque flop remplaçable d'une Doublure. */
    private fun targets(): List<Pair<Int, Int?>> = state.rooms.indices.flatMap { r ->
        val room = state.rooms[r]
        val flops = if (room.activeEffect != RoomEffect.UNDERSTUDY) emptyList()
        else room.seats(view.side).filter { it.flopped }.map { r to it.card.instanceId }
        listOf<Pair<Int, Int?>>(r to null) + flops
    }

    private fun withChoices(plan: TurnPlan, cards: List<CardInstance>): List<TurnPlan> =
        cards.filter { (it.def as? FilmDef)?.ability == MythicAbility.CHOISIS_TON_HISTOIRE }.fold(listOf(plan)) { plans, card ->
            plans.flatMap { p -> StatChoice.entries.map { p.copy(choices = p.choices + (card.instanceId to it)) } }
        }

    private companion object {
        const val MAX_HAND_BITS = 12
        /** Au-delà de ce multiple de [maxPerSubset], les répartitions sont tirées au hasard au lieu d'être toutes essayées. */
        const val EXHAUSTIVE_FACTOR = 4
    }
}
