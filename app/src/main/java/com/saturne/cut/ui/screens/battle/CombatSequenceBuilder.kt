package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.RoomAttack

/**
 * Prépare le déroulé visuel d'un tour : le moteur résout tout d'un coup (les deux attaques d'une salle sont calculées
 * ensemble sur l'état de début de combat), l'écran le montre en images fixes du plateau, dans cet ordre :
 * 1. la révélation des cartes posées ;
 * 2. puis TOUTES les salles, une par une (1, 2, 3), même sans combat. Pour chacune : l'annonce de la salle, l'attaque de
 *    l'adversaire (dégâts sur nos cartes), notre attaque (dégâts sur ses cartes), puis les flops. Une étape vide est sautée.
 * Acte I (pas de combat) : seulement la révélation.
 * PUR et sans règle : chaque image applique des FAITS déjà décidés par le moteur (poses, dégâts, flops).
 * Une carte tombée à 0 par la première attaque n'est marquée flop qu'après les deux (elle attaque quand même).
 */
object CombatSequenceBuilder {
    /** Durées d'affichage de chaque étape, à ajuster au ressenti. */
    const val REVEAL_MILLIS = 1200L
    const val ROOM_INTRO_MILLIS = 1200L
    const val ATTACK_MILLIS = 2000L
    const val FLOP_MILLIS = 1200L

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

    /**
     * [before] : état avant résolution (mains comprises). [events] : résolution puis tour suivant ([TurnStarted] les sépare).
     * Vide si rien ne bouge : l'écran passe alors directement au tour suivant.
     */
    fun build(before: BattleState, events: List<BattleEvent>, config: BattleConfig): List<CombatFrame> {
        val resolution = events.takeWhile { it !is TurnStarted }
        val frames = ArrayList<CombatFrame>()
        val noCombat = resolution.any { it is CombatSkipped && it.reason == CombatSkipReason.ACT_ONE }

        // Révélation (les flops à la pose, comme une salle interdite, se voient dès la révélation en Acte I)
        val revealEvents = resolution.filter { it is CardPlaced || (noCombat && it is CardFlopped) }
        var current = apply(before, revealEvents, before)
        if (revealEvents.isNotEmpty()) frames.add(CombatFrame(roomsUi(current, config), REVEAL_MILLIS))
        if (noCombat) return frames

        for (room in before.rooms.map { it.index }.sorted()) {
            fun step(events: List<BattleEvent>, hold: Long, attack: RoomAttack, hits: Boolean) {
                current = apply(current, events, before)
                val hitMap = HashMap<Int, Int>()
                if (hits) events.filterIsInstance<DamageDealt>().forEach { if (it.amount > 0) hitMap[it.targetInstanceId] = (hitMap[it.targetInstanceId] ?: 0) + it.amount }
                frames.add(CombatFrame(roomsUi(current, config, hits = hitMap), hold, focusRoom = room, attack = attack, damage = hitMap.values.sum()))
            }
            // Annonce de la salle, même sans rien à y voir : on montre l'ordre 1, 2, 3
            step(emptyList(), ROOM_INTRO_MILLIS, RoomAttack.NONE, hits = false)
            val damage = resolution.filterIsInstance<DamageDealt>().filter { it.roomIndex == room }
            val theirs = damage.filter { it.attacker == Side.B }
            val mine = damage.filter { it.attacker == Side.A }
            if (theirs.isNotEmpty()) step(theirs, ATTACK_MILLIS, RoomAttack.THEIRS, hits = true)
            if (mine.isNotEmpty()) step(mine, ATTACK_MILLIS, RoomAttack.MINE, hits = true)
            val flops = resolution.filterIsInstance<CardFlopped>().filter { it.roomIndex == room }
            if (flops.isNotEmpty()) step(flops, FLOP_MILLIS, RoomAttack.NONE, hits = false)
        }
        return frames
    }
}
