package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDrawn
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardRevived
import com.saturne.cut.domain.battle.model.CardStolen
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.HandRebooted
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.RoomValues
import com.saturne.cut.domain.battle.model.RushesOffered
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenCreated
import com.saturne.cut.domain.battle.model.TokenDefs
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/**
 * Effets de salle qui agissent à un instant précis (pioche, énergie, dégâts, jetons, déplacements).
 * CineClap/02-regles/salles.md ; les bonus de stats restent dans [AuraCalculator]. Les effets sont symétriques.
 * [RoomTriggered] n'est émis que si l'effet fait vraiment quelque chose.
 */
internal object RoomResolver {
    /** « À la révélation » : Vidéothèque, Salle des Bides et les autres, pour les salles [revealed] à l'instant. */
    fun onReveal(state: BattleState, revealed: List<Int>, config: BattleConfig, sink: EventSink): BattleState {
        var st = state
        for (index in revealed) {
            st = when (st.rooms[index].effect) {
                RoomEffect.VIDEO_STORE -> videoStore(st, index, config, sink)
                RoomEffect.FLOP_ROOM -> flopRoom(st, index, config, sink)
                RoomEffect.REBOOT -> reboot(st, index, sink)
                RoomEffect.PIRACY -> piracy(st, index, sink)
                RoomEffect.RUSHES -> rushes(st, index, config, sink)
                // Aucun fait à appliquer (voir [BattleState.handsExposed]) : l'annonce suffit au journal et au déroulé
                RoomEffect.SCRIPT_LEAK -> st.also { sink.emitLazy { RoomTriggered(index, RoomEffect.SCRIPT_LEAK) } }
                RoomEffect.EXCLUSIVE, RoomEffect.TICKET_BOOTH, RoomEffect.INTIMATE -> evict(st, index, config, sink)
                else -> st
            }
        }
        return st
    }

    /** Entracte : à l'ouverture du tour (révélation comprise), tous les flops de la salle quittent le plateau. */
    fun intermission(state: BattleState, sink: EventSink): BattleState {
        var st = state
        for (room in state.rooms) {
            if (room.activeEffect != RoomEffect.INTERMISSION) continue
            if (Side.entries.none { side -> room.seats(side).any { it.flopped } }) continue
            sink.emitLazy { RoomTriggered(room.index, room.effect) }
            var next = room
            for (side in Side.entries) {
                val (flops, alive) = room.seats(side).partition { it.flopped }
                for (seat in flops) sink.emitLazy { CardRemoved(side, seat.card.instanceId, room.index) }
                next = next.withSeats(side, alive)
            }
            st = replaceRoom(st, next)
        }
        return st
    }

    /**
     * Remake : à l'ouverture du tour [RoomValues.remakeTurn], le film ou la série flop depuis le plus longtemps de chaque camp
     * (siège le plus bas à égalité, jamais un Navet) revit avec une part de ses PV de base.
     */
    fun remake(state: BattleState, config: BattleConfig, sink: EventSink): BattleState {
        if (state.turn != config.roomValues.remakeTurn) return state
        var st = state
        for (room in state.rooms) {
            if (room.activeEffect != RoomEffect.REMAKE) continue
            val targets = Side.entries.map { side ->
                val seats = room.seats(side)
                seats.indices
                    .filter { seats[it].flopped && seats[it].card.def is FilmDef && seats[it].card.def !== TokenDefs.NAVET }
                    .minByOrNull { seats[it].floppedTurn }
            }
            if (targets.all { it == null }) continue
            sink.emitLazy { RoomTriggered(room.index, room.effect) }
            var next = room
            for (side in Side.entries) {
                val i = targets[side.ordinal] ?: continue
                val seats = next.seats(side)
                val seat = seats[i]
                val pv = (seat.card.def as FilmDef).pv
                val divisor = config.roomValues.remakePvDivisor
                val damage = pv - (pv + divisor - 1) / divisor
                sink.emitLazy { CardRevived(side, seat.card.instanceId, room.index, damage) }
                next = next.withSeats(side, seats.mapIndexed { j, s -> if (j == i) s.copy(flopped = false, damage = damage, floppedTurn = 0) else s })
            }
            st = replaceRoom(st, next)
        }
        return st
    }

    /**
     * Carré VIP et Bar à Popcorn : énergie en plus au début du tour, selon les PV restants de chaque camp dans la salle
     * (rien à égalité ; au Bar à Popcorn, rien non plus si un camp est à 0 PV). Renvoie le bonus de chaque camp, indexé par [Side.ordinal].
     */
    fun energyBonus(state: BattleState, config: BattleConfig, sink: EventSink): IntArray {
        val bonus = IntArray(Side.entries.size)
        for (room in state.rooms) {
            val effect = room.activeEffect
            if (effect != RoomEffect.VIP && effect != RoomEffect.POPCORN_BAR) continue
            val a = remainingPv(state, room, Side.A, config)
            val b = remainingPv(state, room, Side.B, config)
            if (a == b || (effect == RoomEffect.POPCORN_BAR && minOf(a, b) == 0)) continue
            val leader = if (a > b) Side.A else Side.B
            val side = if (effect == RoomEffect.VIP) leader else leader.opponent
            sink.emitLazy { RoomTriggered(room.index, effect, side) }
            bonus[side.ordinal] += if (effect == RoomEffect.VIP) config.roomValues.vipEnergy else config.roomValues.popcornEnergy
        }
        return bonus
    }

    /** Salle de Montage : chaque camp qui pose ici ce tour-ci pioche, une seule fois par tour. */
    fun onPlacement(state: BattleState, planA: TurnPlan, planB: TurnPlan, sink: EventSink, config: BattleConfig): BattleState {
        var st = state
        for (room in state.rooms) {
            if (room.activeEffect != RoomEffect.EDITING_ROOM) continue
            val sides = Side.entries.filter { side ->
                val plan = if (side == Side.A) planA else planB
                plan.placements.any { it.roomIndex == room.index } && st.player(side).deck.isNotEmpty()
            }
            if (sides.isEmpty()) continue
            sink.emitLazy { RoomTriggered(room.index, room.effect, sides.singleOrNull()) }
            for (side in sides) st = draw(st, side, config.roomValues.editingRoomCards, sink)
        }
        return st
    }

    /**
     * Critique Assassine : au tour [RoomValues.criticTurn], avant le combat, la carte au plus de PV restants de chaque
     * camp en perd la moitié (arrondi au supérieur). Rien dans une salle figée par Temps figé.
     */
    fun critic(state: BattleState, config: BattleConfig, sink: EventSink): BattleState {
        if (state.turn != config.roomValues.criticTurn) return state
        var st = state
        for (room in state.rooms) {
            if (room.activeEffect != RoomEffect.CRITIC || AbilityResolver.isFrozen(room, state.turn)) continue
            // Les deux cibles se choisissent sur le même plateau, avant toute perte
            val pv = Side.entries.map { effectivePv(st, room, it, config) }
            val targets = Side.entries.map { CombatResolver.toughest(room.seats(it), pv[it.ordinal]) }
            if (targets.all { it < 0 }) continue
            sink.emitLazy { RoomTriggered(room.index, room.effect) }
            var next = room
            for (side in Side.entries) {
                val i = targets[side.ordinal]
                if (i < 0) continue
                val seats = next.seats(side)
                val seat = seats[i]
                val divisor = config.roomValues.criticPvDivisor
                val loss = ((pv[side.ordinal][i] - seat.damage).coerceAtLeast(0) + divisor - 1) / divisor
                sink.emitLazy { DamageDealt(room.index, side.opponent, seat.card.instanceId, loss, 0, DamageDealt.ROOM_SOURCE) }
                val hit = seats.mapIndexed { j, s -> if (j == i) s.copy(damage = s.damage + loss) else s }
                next = next.withSeats(side, FlopControl.apply(room.index, side, hit, pv[side.ordinal], sink))
            }
            st = replaceRoom(st, next)
        }
        return st
    }

    /** Rappel : une pioche par carte devenue flop ici pendant le tour ([before] : l'état d'avant les poses). */
    fun recall(state: BattleState, before: BattleState, config: BattleConfig, sink: EventSink): BattleState {
        var st = state
        for (room in state.rooms) {
            if (room.activeEffect != RoomEffect.RECALL) continue
            val flops = IntArray(Side.entries.size)
            for (side in Side.entries) {
                val already = before.rooms[room.index].seats(side).filter { it.flopped }.mapTo(HashSet()) { it.card.instanceId }
                flops[side.ordinal] = room.seats(side).count { it.flopped && it.card.instanceId !in already }
            }
            val sides = Side.entries.filter { flops[it.ordinal] > 0 && st.player(it).deck.isNotEmpty() }
            if (sides.isEmpty()) continue
            sink.emitLazy { RoomTriggered(room.index, room.effect, sides.singleOrNull()) }
            for (side in sides) st = draw(st, side, flops[side.ordinal] * config.roomValues.recallCardsPerFlop, sink)
        }
        return st
    }

    // --- Effets à la révélation ------------------------------------------------------------------

    private fun videoStore(state: BattleState, index: Int, config: BattleConfig, sink: EventSink): BattleState {
        if (Side.entries.all { state.player(it).deck.isEmpty() }) return state
        sink.emitLazy { RoomTriggered(index, RoomEffect.VIDEO_STORE) }
        var st = state
        for (side in Side.entries) st = draw(st, side, config.roomValues.videoStoreCards, sink)
        return st
    }

    /**
     * Reboot : chaque camp remet sa main dans son deck, mélange et repioche autant de cartes (les mêmes peuvent revenir).
     * Une carte adverse vue par Premiers mots est oubliée, sa main n'étant plus la même.
     */
    private fun reboot(state: BattleState, index: Int, sink: EventSink): BattleState {
        if (Side.entries.all { state.player(it).hand.isEmpty() }) return state
        sink.emitLazy { RoomTriggered(index, RoomEffect.REBOOT) }
        var st = state
        for (side in Side.entries) {
            val player = st.player(side)
            val count = player.hand.size
            if (count == 0) continue
            sink.emitLazy { HandRebooted(side, player.hand.map { it.instanceId }) }
            val random = Random(state.reshuffleSeed + index * Side.entries.size + side.ordinal)
            val pool = (player.deck + player.hand).shuffled(random)
            val hand = pool.take(count)
            hand.forEach { c -> sink.emitLazy { CardDrawn(side, c.instanceId) } }
            st = st.withPlayer(side, player.copy(deck = pool.drop(count), hand = hand))
            val viewer = st.player(side.opponent)
            if (viewer.seenOpponentCard != null) st = st.withPlayer(side.opponent, viewer.copy(seenOpponentCard = null))
        }
        return st
    }

    /**
     * Piratage : la carte au coût imprimé le plus élevé de chaque main (à égalité, la dernière piochée) passe chez
     * l'adversaire. Les deux sont désignées avant tout transfert ; une main vide reçoit quand même la carte de l'autre.
     */
    private fun piracy(state: BattleState, index: Int, sink: EventSink): BattleState {
        // La main est dans l'ordre des pioches : à coût égal, la plus loin dans la liste est la dernière arrivée
        val taken = Side.entries.map { side ->
            val hand = state.player(side).hand
            hand.indices.maxWithOrNull(compareBy<Int> { hand[it].def.cost }.thenBy { it })?.let { hand[it] }
        }
        if (taken.all { it == null }) return state
        sink.emitLazy { RoomTriggered(index, RoomEffect.PIRACY) }
        val moved = taken.mapNotNullTo(HashSet()) { it?.instanceId }
        var st = state
        for (side in Side.entries) {
            val lost = taken[side.ordinal]
            val gained = taken[side.opponent.ordinal]
            if (lost != null) sink.emitLazy { CardStolen(side, lost.instanceId) }
            val player = st.player(side)
            val hand = player.hand.filter { it.instanceId != lost?.instanceId } + listOfNotNull(gained)
            // Une carte vue qui change de main n'est plus une carte adverse connue
            val seen = player.seenOpponentCard?.takeIf { it !in moved }
            st = st.withPlayer(side, player.copy(hand = hand, seenOpponentCard = seen))
        }
        return st
    }

    /**
     * Rushes : les prochaines cartes de chaque pioche sont mises de côté jusqu'au choix. S'il n'en reste qu'une, elle va en
     * main sans choix.
     */
    private fun rushes(state: BattleState, index: Int, config: BattleConfig, sink: EventSink): BattleState {
        if (Side.entries.all { state.player(it).deck.isEmpty() }) return state
        sink.emitLazy { RoomTriggered(index, RoomEffect.RUSHES) }
        var st = state
        for (side in Side.entries) {
            val player = st.player(side)
            val offered = player.deck.take(config.roomValues.rushesCards)
            st = when (offered.size) {
                0 -> st
                1 -> draw(st, side, 1, sink)
                else -> {
                    sink.emitLazy { RushesOffered(side, offered.map { it.instanceId }) }
                    st.withPlayer(side, player.copy(deck = player.deck.drop(offered.size), rushes = offered))
                }
            }
        }
        return st
    }

    /**
     * Salle des Bides : des jetons Navet (flop dès leur arrivée) dans les sièges libres de chaque autre salle, pour les
     * deux camps. Dans une salle Rappel déjà révélée, un Navet compte comme un flop.
     */
    private fun flopRoom(state: BattleState, index: Int, config: BattleConfig, sink: EventSink): BattleState {
        val perRoom = config.roomValues.flopRoomTokensPerRoom
        val others = state.rooms.filter { it.index != index }
        if (others.none { r -> Side.entries.any { RoomRules.canSeat(r.activeEffect, r.seats(it), TokenDefs.NAVET, config) } }) return state
        sink.emitLazy { RoomTriggered(index, RoomEffect.FLOP_ROOM) }
        var st = state
        val recalled = ArrayList<Pair<Int, List<Side>>>()
        for (other in others) {
            val received = ArrayList<Side>()
            for (side in Side.entries) {
                repeat(perRoom) {
                    val room = st.rooms[other.index]
                    if (!RoomRules.canSeat(room.activeEffect, room.seats(side), TokenDefs.NAVET, config)) return@repeat
                    val card = CardInstance(st.nextTokenId, TokenDefs.NAVET)
                    sink.emitLazy { TokenCreated(side, room.index, card, true) }
                    val seat = SeatedCard(card, flopped = true, placedTurn = st.turn)
                    st = replaceRoom(st, room.withSeats(side, room.seats(side) + seat)).copy(nextTokenId = st.nextTokenId + 1)
                    received += side
                }
            }
            if (other.activeEffect == RoomEffect.RECALL && received.isNotEmpty()) recalled += other.index to received
        }
        for ((room, sides) in recalled) {
            if (sides.all { st.player(it).deck.isEmpty() }) continue
            sink.emitLazy { RoomTriggered(room, RoomEffect.RECALL, sides.distinct().singleOrNull()) }
            for (side in sides) st = draw(st, side, config.roomValues.recallCardsPerFlop, sink)
        }
        return st
    }

    /** Convention : à l'ouverture du tour [RoomValues.conventionTurn], avant les poses. */
    fun conventions(state: BattleState, config: BattleConfig, sink: EventSink): BattleState {
        if (state.turn != config.roomValues.conventionTurn) return state
        var st = state
        for (room in state.rooms) {
            if (room.activeEffect == RoomEffect.CONVENTION) st = convention(st, room.index, config, sink)
        }
        return st
    }

    /**
     * Convention : les personnes des autres salles viennent ici tant qu'il reste des sièges, dans l'ordre des salles puis
     * des sièges. Un film qui perd ainsi son bonus ne flop qu'à la résolution du tour.
     */
    private fun convention(state: BattleState, index: Int, config: BattleConfig, sink: EventSink): BattleState {
        var st = state
        var triggered = false
        for (side in Side.entries) {
            for (other in state.rooms) {
                if (other.index == index) continue
                for (seat in other.seats(side)) {
                    val here = st.rooms[index]
                    if (seat.card.def !is PersonDef || seat.flopped) continue
                    if (!RoomRules.canSeat(here.activeEffect, here.seats(side), seat.card.def, config)) continue
                    if (!triggered) {
                        triggered = true
                        sink.emitLazy { RoomTriggered(index, RoomEffect.CONVENTION) }
                    }
                    val id = seat.card.instanceId
                    sink.emitLazy { CardMoved(side, id, other.index, index) }
                    val from = st.rooms[other.index]
                    st = replaceRoom(st, from.withSeats(side, from.seats(side).filter { it.card.instanceId != id }))
                    st = replaceRoom(st, here.withSeats(side, here.seats(side) + seat))
                }
            }
        }
        return st
    }

    /**
     * Pose à l'aveugle : à la révélation, les cartes que la salle refuse deviennent flop (aucun remboursement).
     * Exclusif et Guichet ne visent que les cartes jouées ici (ni jetons ni cartes déplacées) ; Guichet garde la première de
     * chaque tour. Salle Intimiste : tout ce qui dépasse ses sièges.
     */
    private fun evict(state: BattleState, index: Int, config: BattleConfig, sink: EventSink): BattleState {
        var room = state.rooms[index]
        val effect = room.effect
        var triggered = false
        for (side in Side.entries) {
            val playedByTurn = HashMap<Int, Int>()
            val seats = room.seats(side).mapIndexed { i, seat ->
                val played = !seat.moved && !TokenDefs.isToken(seat.card.def)
                val refused = when {
                    effect == RoomEffect.INTIMATE -> i >= config.roomValues.intimateSeats
                    !played -> false
                    else -> {
                        val before = playedByTurn.getOrDefault(seat.placedTurn, 0)
                        playedByTurn[seat.placedTurn] = before + 1
                        RoomRules.forbids(effect, seat.card.def, before, config)
                    }
                }
                if (!refused || seat.flopped) return@mapIndexed seat
                if (!triggered) {
                    triggered = true
                    sink.emitLazy { RoomTriggered(index, effect) }
                }
                sink.emitLazy { CardFlopped(side, seat.card.instanceId, index) }
                seat.copy(flopped = true)
            }
            room = room.withSeats(side, seats)
        }
        return if (triggered) replaceRoom(state, room) else state
    }

    // --- Outils ----------------------------------------------------------------------------------

    private fun draw(state: BattleState, side: Side, count: Int, sink: EventSink): BattleState {
        var player = state.player(side)
        repeat(count) { player = BattleEngine.draw(player, side, sink) }
        return state.withPlayer(side, player)
    }

    private fun replaceRoom(state: BattleState, room: RoomState): BattleState =
        state.copy(rooms = state.rooms.map { if (it.index == room.index) room else it })

    private fun effectivePv(state: BattleState, room: RoomState, side: Side, config: BattleConfig): IntArray {
        val seats = room.seats(side)
        val pv = IntArray(seats.size)
        AuraCalculator.compute(
            seats, room.activeEffect, state.turn, config, IntArray(seats.size), pv,
            opponents = room.seats(side.opponent), roomIndex = room.index, camp = CampContext.of(state, side),
        )
        return pv
    }

    /** PV restants d'un camp dans la salle, comme au comptage de la capture. */
    private fun remainingPv(state: BattleState, room: RoomState, side: Side, config: BattleConfig): Int {
        val seats = room.seats(side)
        val pv = effectivePv(state, room, side, config)
        var total = 0
        for (i in seats.indices) if (!seats[i].flopped) total += (pv[i] - seats[i].damage).coerceAtLeast(0)
        return total
    }
}
