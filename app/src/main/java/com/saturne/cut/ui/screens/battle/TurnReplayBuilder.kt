package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.fixtures.RoomInfo
import com.saturne.cut.domain.battle.model.*

/**
 * Prépare le rejeu d'un tour : une suite d'images fixes du plateau (cartes révélées, bonus, dégâts, flops, salle révélée).
 * PUR et sans règle : chaque image applique des FAITS déjà décidés par le moteur (poses, dégâts, flops), dans l'ordre
 * des événements. Le résultat final de [apply] est identique à l'état du moteur (vérifié par les tests).
 */
object TurnReplayBuilder {
    private const val HOLD_REVEAL = 1100L
    private const val HOLD_COMBAT = 1400L
    private const val HOLD_INFO = 1000L

    /** Applique poses, dégâts et flops de [events] (jusqu'au prochain [TurnStarted]) sur [state]. */
    fun apply(state: BattleState, events: List<BattleEvent>, hands: BattleState = state): BattleState {
        var rooms = state.rooms
        for (e in events) {
            if (e is TurnStarted) break
            rooms = applyOne(rooms, hands, e)
        }
        return state.copy(rooms = rooms)
    }

    private fun applyOne(rooms: List<RoomState>, hands: BattleState, e: BattleEvent): List<RoomState> = when (e) {
        is CardPlaced -> {
            val card = hands.player(e.side).hand.first { it.instanceId == e.instanceId }
            update(rooms, e.roomIndex, e.side) { it + SeatedCard(card) }
        }
        is DamageDealt -> update(rooms, e.roomIndex, e.attacker.opponent) { seats ->
            seats.map { if (it.card.instanceId == e.targetInstanceId) it.copy(damage = it.damage + e.amount) else it }
        }
        is CardFlopped -> update(rooms, e.roomIndex, e.side) { seats ->
            seats.map { if (it.card.instanceId == e.instanceId) it.copy(flopped = true) else it }
        }
        else -> rooms
    }

    private fun update(rooms: List<RoomState>, index: Int, side: Side, f: (List<SeatedCard>) -> List<SeatedCard>): List<RoomState> =
        rooms.map { if (it.index == index) it.withSeats(side, f(it.seats(side))) else it }

    private fun isPersonPlacement(e: BattleEvent, hands: BattleState): Boolean =
        e is CardPlaced && hands.player(e.side).hand.first { it.instanceId == e.instanceId }.def is PersonDef

    /**
     * [before] : état avant résolution (mains comprises). [after] : état après résolution et ouverture du tour suivant.
     * [events] : résolution puis tour suivant ([TurnStarted] les sépare). [names] : titres pour les légendes.
     */
    fun build(before: BattleState, after: BattleState, events: List<BattleEvent>, names: Map<Int, String>, config: BattleConfig): List<ReplayFrame> {
        val resolution = events.takeWhile { it !is TurnStarted }
        val next = events.dropWhile { it !is TurnStarted }
        val frames = ArrayList<ReplayFrame>()
        fun n(id: Int) = names[id] ?: "une carte"
        fun frame(state: BattleState, caption: String, hold: Long, hits: Map<Int, Int> = emptyMap()) =
            frames.add(ReplayFrame(roomsUi(state, config, hits = hits), caption, hold))

        val placed = resolution.filterIsInstance<CardPlaced>()
        val newPersons = resolution.filter { isPersonPlacement(it, before) }
        val opp = placed.count { it.side == Side.B }
        val revealCaption = (if (config.isLastTurn(before.turn)) "Dernier jour : bonus des personnes renforcés. " else "") +
            if (opp > 0) "L'adversaire révèle ${if (opp == 1) "1 carte" else "$opp cartes"}." else "L'adversaire ne pose aucune carte."

        var current = apply(before, resolution.filter { it !in newPersons })
        if (placed.isNotEmpty()) frame(current, revealCaption, HOLD_REVEAL)
        if (newPersons.isNotEmpty()) {
            current = apply(before, resolution.filter { it is CardPlaced })
            frame(current, "Les bonus des personnes s'appliquent.", HOLD_REVEAL)
        } else {
            current = apply(before, resolution.filter { it is CardPlaced })
        }
        if (resolution.any { it is CombatSkipped && it.reason == CombatSkipReason.ACT_ONE }) {
            frame(current, "Acte I : pas de combat avant le tour ${config.combatStartTurn}.", HOLD_INFO)
        }

        // Combat, salle par salle : dégâts puis flops (un groupe = une image)
        val combat = resolution.filter { it is DamageDealt || it is CardFlopped || (it is CombatSkipped && it.reason == CombatSkipReason.DRIVE_IN) }
        var i = 0
        while (i < combat.size) {
            val first = combat[i]
            val kind = first::class
            val room = roomIndexOf(first)
            var j = i
            while (j < combat.size && combat[j]::class == kind && roomIndexOf(combat[j]) == room) j++
            val group = combat.subList(i, j)
            val label = "Salle ${room + 1}"
            when (first) {
                is DamageDealt -> {
                    current = apply(current, group, before)
                    val dealt = group.filterIsInstance<DamageDealt>()
                    val mine = dealt.filter { it.attacker == Side.A }.sumOf { it.amount }
                    val theirs = dealt.filter { it.attacker == Side.B }.sumOf { it.amount }
                    val hits = HashMap<Int, Int>()
                    dealt.forEach { if (it.amount > 0) hits[it.targetInstanceId] = (hits[it.targetInstanceId] ?: 0) + it.amount }
                    frame(current, "$label : vous infligez $mine, l'adversaire inflige $theirs.", HOLD_COMBAT, hits)
                }
                is CardFlopped -> {
                    current = apply(current, group, before)
                    val flops = group.filterIsInstance<CardFlopped>()
                    frame(current, "FLOP ! $label : ${flops.joinToString(", ") { n(it.instanceId) }}.", HOLD_COMBAT)
                }
                else -> frame(current, "$label : Drive-in, aucun combat.", HOLD_INFO)
            }
            i = j
        }

        val revealed = next.filterIsInstance<RoomRevealed>()
        if (revealed.isNotEmpty() && after.phase != TurnPhase.FINISHED) {
            val text = revealed.joinToString(" ") {
                val info = RoomInfo.of(it.effect, config.roomValues)
                "Salle ${it.roomIndex + 1} révélée : ${info.cinemaName}."
            }
            frame(after, text, HOLD_REVEAL)
        }
        return frames
    }

    private fun roomIndexOf(e: BattleEvent): Int = when (e) {
        is DamageDealt -> e.roomIndex
        is CardFlopped -> e.roomIndex
        is CombatSkipped -> e.roomIndex
        else -> -1
    }
}
