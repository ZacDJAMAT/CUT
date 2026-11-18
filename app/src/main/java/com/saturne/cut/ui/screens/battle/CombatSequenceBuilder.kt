package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.ui.components.battle.RoomAttack

/**
 * Prépare le déroulé visuel d'un tour : le moteur résout tout d'un coup (les deux attaques d'une salle sont calculées
 * ensemble sur l'état de début de combat), l'écran le montre en images fixes du plateau, dans cet ordre :
 * 1. la révélation des cartes posées ;
 * 2. une image par capacité mythique qui se déclenche (légende « Titre : Capacité »), avec ses effets : bonus, jetons,
 *    déplacements, dégâts, flops ;
 * 3. puis TOUTES les salles, une par une (1, 2, 3), même sans combat. Pour chacune : l'annonce de la salle, l'attaque de
 *    l'adversaire (dégâts sur nos cartes), notre attaque (dégâts sur ses cartes), puis les flops. Une étape vide est sautée.
 * Acte I (pas de combat) : la révélation et les capacités.
 * PUR et sans règle : chaque image applique des FAITS déjà décidés par le moteur (poses, dégâts, flops).
 * Une carte tombée à 0 par la première attaque n'est marquée flop qu'après les deux (elle attaque quand même).
 */
object CombatSequenceBuilder {
    /** Durées d'affichage de chaque étape, à ajuster au ressenti. */
    const val REVEAL_MILLIS = 1200L
    const val ABILITY_MILLIS = 1400L
    const val ROOM_INTRO_MILLIS = 1200L
    const val ATTACK_MILLIS = 2000L
    const val FLOP_MILLIS = 1200L

    /** Applique poses, effets de capacités, dégâts et flops de [events] (jusqu'au prochain [TurnStarted]) sur [state]. */
    fun apply(state: BattleState, events: List<BattleEvent>, hands: BattleState = state): BattleState {
        var st = state
        for (e in events) {
            if (e is TurnStarted) break
            st = applyOne(st, hands, e)
        }
        return st
    }

    private fun applyOne(st: BattleState, hands: BattleState, e: BattleEvent): BattleState = when (e) {
        is CardPlaced -> {
            val card = hands.player(e.side).hand.first { it.instanceId == e.instanceId }
            st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { it + SeatedCard(card, placedTurn = hands.turn) })
        }
        is DamageDealt -> st.copy(rooms = update(st.rooms, e.roomIndex, e.attacker.opponent) { seats ->
            seats.map { if (it.card.instanceId == e.targetInstanceId) it.copy(damage = it.damage + e.amount) else it }
        })
        is CardFlopped -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats ->
            seats.map { if (it.card.instanceId == e.instanceId) it.copy(flopped = true) else it }
        })
        is SeatModified -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) { seats ->
            seats.map { if (it.card.instanceId == e.instanceId) it.copy(atkMod = e.atkMod, pvMod = e.pvMod) else it }
        })
        is CardMoved -> {
            val seat = st.rooms.first { it.index == e.fromRoom }.seats(e.side).firstOrNull { it.card.instanceId == e.instanceId }
            if (seat == null) st else st.copy(
                rooms = update(update(st.rooms, e.fromRoom, e.side) { seats -> seats.filter { it.card.instanceId != e.instanceId } }, e.toRoom, e.side) { it + seat },
            )
        }
        is TokenCreated -> st.copy(rooms = update(st.rooms, e.roomIndex, e.side) {
            it + SeatedCard(e.card, flopped = e.flopped, placedTurn = hands.turn)
        })
        is GlobalAtkChanged -> st.withPlayer(e.side, st.player(e.side).copy(globalAtkBonus = e.total))
        else -> st
    }

    private fun update(rooms: List<RoomState>, index: Int, side: Side, f: (List<SeatedCard>) -> List<SeatedCard>): List<RoomState> =
        rooms.map { if (it.index == index) it.withSeats(side, f(it.seats(side))) else it }

    /** Titre de la carte [id], cherchée sur le plateau puis dans les deux mains. */
    private fun nameOf(state: BattleState, id: Int): String {
        val def = state.rooms.flatMap { it.seatsA + it.seatsB }.map { it.card }.firstOrNull { it.instanceId == id }?.def
            ?: (state.playerA.hand + state.playerB.hand).firstOrNull { it.instanceId == id }?.def
        return def?.let(::displayName) ?: "Une carte"
    }

    /**
     * [before] : état avant résolution (mains comprises). [events] : résolution puis tour suivant ([TurnStarted] les sépare).
     * Vide si rien ne bouge : l'écran passe alors directement au tour suivant.
     */
    fun build(before: BattleState, events: List<BattleEvent>, config: BattleConfig): List<CombatFrame> {
        val resolution = events.takeWhile { it !is TurnStarted }
        val frames = ArrayList<CombatFrame>()
        val noCombat = resolution.any { it is CombatSkipped && it.reason == CombatSkipReason.ACT_ONE }

        // Phase des capacités : entre la révélation et les premières auras
        val start = resolution.indexOfFirst { it is CardsRevealed } + 1
        val end = (start until resolution.size).firstOrNull { resolution[it] is AuraComputed || resolution[it] is CombatSkipped } ?: resolution.size
        val segment = resolution.subList(start, end)
        // Les flops de cette phase sont montrés avec la capacité, jamais une seconde fois dans la salle
        val abilityFlops = if (segment.any { it is AbilityTriggered }) segment.filterIsInstance<CardFlopped>().mapTo(HashSet()) { it.instanceId } else emptySet()

        // Révélation (les flops à la pose, comme une salle interdite, se voient dès la révélation en Acte I)
        val revealEvents = resolution.filter { it is CardPlaced || (noCombat && it is CardFlopped && it.instanceId !in abilityFlops) }
        var current = apply(before, revealEvents, before)
        if (revealEvents.isNotEmpty()) frames.add(CombatFrame(roomsUi(current, config), REVEAL_MILLIS))

        // Une image par capacité déclenchée, avec tout ce qu'elle provoque
        val groups = ArrayList<List<BattleEvent>>()
        var group: MutableList<BattleEvent>? = null
        for (e in segment) {
            if (e is AbilityTriggered) { group = mutableListOf(e); groups += group } else group?.add(e)
        }
        for (g in groups) {
            val trigger = g.first() as AbilityTriggered
            current = apply(current, g, before)
            val hits = HashMap<Int, Int>()
            g.filterIsInstance<DamageDealt>().forEach { if (it.amount > 0) hits[it.targetInstanceId] = (hits[it.targetInstanceId] ?: 0) + it.amount }
            frames.add(
                CombatFrame(
                    roomsUi(current, config, hits = hits), ABILITY_MILLIS, focusRoom = trigger.roomIndex,
                    damage = hits.values.sum(), caption = "${nameOf(before, trigger.instanceId)} : ${trigger.ability.label}",
                ),
            )
        }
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
            val damage = resolution.filterIsInstance<DamageDealt>().filter { it.roomIndex == room && it.source == null }
            val theirs = damage.filter { it.attacker == Side.B }
            val mine = damage.filter { it.attacker == Side.A }
            if (theirs.isNotEmpty()) step(theirs, ATTACK_MILLIS, RoomAttack.THEIRS, hits = true)
            if (mine.isNotEmpty()) step(mine, ATTACK_MILLIS, RoomAttack.MINE, hits = true)
            val flops = resolution.filterIsInstance<CardFlopped>().filter { it.roomIndex == room && it.instanceId !in abilityFlops }
            if (flops.isNotEmpty()) step(flops, FLOP_MILLIS, RoomAttack.NONE, hits = false)
        }
        return frames
    }
}
