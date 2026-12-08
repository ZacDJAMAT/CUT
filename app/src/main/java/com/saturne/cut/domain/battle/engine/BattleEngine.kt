package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.AuraComputed
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardDrawn
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardsRevealed
import com.saturne.cut.domain.battle.model.CombatSkipReason
import com.saturne.cut.domain.battle.model.CombatSkipped
import com.saturne.cut.domain.battle.model.DrawSkipReason
import com.saturne.cut.domain.battle.model.DrawSkipped
import com.saturne.cut.domain.battle.model.EnergySet
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GameEnded
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomRevealed
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.model.TurnStarted
import kotlin.random.Random

/**
 * Moteur de combat CinéClap : fonctions pures, déterministes, sans état interne.
 * Le hasard (mélange des decks, tirage des salles) vient uniquement de [Random] fourni à [newGame].
 */
object BattleEngine {
    fun newGame(
        deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, random: Random, sink: EventSink = NoOpSink,
    ): BattleState {
        require(deckA.size <= CardInstance.SIDE_B_OFFSET && deckB.size <= CardInstance.SIDE_B_OFFSET) { "deck trop grand" }
        val shuffledA = deckA.mapIndexed { i, d -> CardInstance(i, d) }.shuffled(random)
        val shuffledB = deckB.mapIndexed { i, d -> CardInstance(CardInstance.SIDE_B_OFFSET + i, d) }.shuffled(random)
        val drawn = drawRoomEffects(config, random)
        val effects = if (config.forcedRooms.isEmpty()) drawn else withForced(drawn, config, random)
        val rooms = effects.mapIndexed { i, e -> RoomState(i, e, revealed = false, seatsA = emptyList(), seatsB = emptyList()) }
        val hand = config.startingHandSize
        val a = PlayerState(shuffledA.drop(hand), shuffledA.take(hand), 0)
        val b = PlayerState(shuffledB.drop(hand), shuffledB.take(hand), 0)
        a.hand.forEach { c -> sink.emitLazy { CardDrawn(Side.A, c.instanceId) } }
        b.hand.forEach { c -> sink.emitLazy { CardDrawn(Side.B, c.instanceId) } }
        // Tirée en dernier : les decks et les salles d'une graine donnée ne changent pas
        return BattleState(0, TurnPhase.IDLE, a, b, rooms, null, reshuffleSeed = random.nextLong())
    }

    /** Pioche, énergie (n au tour n, non conservée) et révélation d'une salle. */
    fun beginTurn(state: BattleState, config: BattleConfig, sink: EventSink = NoOpSink): BattleState {
        check(state.phase == TurnPhase.IDLE && state.turn < config.turns) { "beginTurn impossible en phase ${state.phase}, tour ${state.turn}" }
        val turn = state.turn + 1
        sink.emitLazy { TurnStarted(turn) }
        val rooms = state.rooms.map { r ->
            if (!r.revealed && config.roomRevealTurns.getOrElse(r.index) { Int.MAX_VALUE } <= turn) {
                sink.emitLazy { RoomRevealed(r.index, r.effect) }
                r.copy(revealed = true)
            } else r
        }
        var next = state.copy(turn = turn, phase = TurnPhase.PLANNING, rooms = rooms)
        // Le ménage passe avant les effets de révélation : un Navet arrivé à cet instant garde son siège un tour
        next = RoomResolver.intermission(next, sink)
        next = RoomResolver.remake(next, config, sink)
        next = RoomResolver.conventions(next, config, sink)
        next = RoomResolver.onReveal(next, rooms.filter { it.revealed && !state.rooms[it.index].revealed }.map { it.index }, config, sink)
        val roomEnergy = RoomResolver.energyBonus(next, config, sink)
        for (side in Side.entries) {
            val energy = config.energyAt(turn) + next.player(side).bonusEnergy + roomEnergy[side.ordinal]
            sink.emitLazy { EnergySet(side, energy) }
            next = next.withPlayer(side, draw(next.player(side), side, sink).copy(energy = energy, bonusEnergy = 0))
        }
        return next
    }

    /** Résout un tour : pose simultanée, auras, flops, combat (selon l'acte), et au dernier tour capture et victoire. */
    fun resolveTurn(
        state: BattleState, planA: TurnPlan, planB: TurnPlan, config: BattleConfig, sink: EventSink = NoOpSink,
    ): TurnResolution {
        check(state.phase == TurnPhase.PLANNING) { "resolveTurn impossible en phase ${state.phase}" }
        // Un choix resté en attente (Rushes) est fait d'office : la carte entre en main avant les poses
        val ready = autoChooseRushes(autoChooseRushes(state, Side.A, sink), Side.B, sink)
        MoveValidator.validate(ready, Side.A, planA, config)?.let { return TurnResolution.Rejected(Side.A, it) }
        MoveValidator.validate(ready, Side.B, planB, config)?.let { return TurnResolution.Rejected(Side.B, it) }

        var st = travel(ready, planA, planB, sink)
        st = place(st, Side.A, planA, config, sink)
        st = place(st, Side.B, planB, config, sink)
        sink.emitLazy { CardsRevealed(st.turn) }
        st = RoomResolver.onPlacement(st, planA, planB, sink, config)
        st = AbilityResolver.onReveal(st, planA, planB, config, sink)
        st = RoomResolver.critic(st, config, sink)
        st = resolveRooms(st, config, sink)
        // Au dernier tour, une carte piochée ne servirait plus
        if (!config.isLastTurn(st.turn)) st = RoomResolver.recall(st, ready, config, sink)
        st = noteFlops(st)

        if (config.isLastTurn(st.turn)) {
            val captures = CaptureResolver.capture(st, config, sink)
            val outcome = CaptureResolver.outcome(captures)
            sink.emitLazy { GameEnded(outcome) }
            st = st.copy(phase = TurnPhase.FINISHED, outcome = outcome)
        } else {
            st = st.copy(phase = TurnPhase.IDLE)
        }
        return TurnResolution.Resolved(st)
    }

    /** Rushes : [instanceId] rejoint la main de [side], les autres cartes montrées passent sous sa pioche. */
    fun chooseRushes(state: BattleState, side: Side, instanceId: Int, sink: EventSink = NoOpSink): BattleState {
        val player = state.player(side)
        val chosen = player.rushes.firstOrNull { it.instanceId == instanceId } ?: return state
        sink.emitLazy { CardDrawn(side, instanceId) }
        val rest = player.rushes.filter { it.instanceId != instanceId }
        return state.withPlayer(side, player.copy(hand = player.hand + chosen, deck = player.deck + rest, rushes = emptyList()))
    }

    /** Choix d'office (IA, simulations) : la carte au coût le plus élevé, la première à égalité. */
    fun autoChooseRushes(state: BattleState, side: Side, sink: EventSink = NoOpSink): BattleState {
        val best = state.player(side).rushes.maxByOrNull { it.def.cost } ?: return state
        return chooseRushes(state, side, best.instanceId, sink)
    }

    /** Date les flops du tour, quelle qu'en soit la cause (combat, capacité, salle, jeton). */
    private fun noteFlops(state: BattleState): BattleState {
        fun List<SeatedCard>.noted() =
            if (none { it.flopped && it.floppedTurn == 0 }) this
            else map { if (it.flopped && it.floppedTurn == 0) it.copy(floppedTurn = state.turn) else it }
        return state.copy(rooms = state.rooms.map { it.copy(seatsA = it.seatsA.noted(), seatsB = it.seatsB.noted()) })
    }

    /** Pioche une carte si le deck le permet (la main n'a pas de limite) ; partagée avec les capacités et les salles. */
    internal fun draw(p: PlayerState, side: Side, sink: EventSink): PlayerState = when {
        p.deck.isEmpty() -> {
            sink.emitLazy { DrawSkipped(side, DrawSkipReason.DECK_EMPTY) }
            p
        }
        else -> {
            val card = p.deck[0]
            sink.emitLazy { CardDrawn(side, card.instanceId) }
            p.copy(deck = p.deck.drop(1), hand = p.hand + card)
        }
    }

    /** Cinéma Ambulant : les déplacements des deux camps, révélés ensemble avant les poses. */
    private fun travel(state: BattleState, planA: TurnPlan, planB: TurnPlan, sink: EventSink): BattleState {
        val moves = listOf(Side.A to planA.moves, Side.B to planB.moves)
        if (moves.all { it.second.isEmpty() }) return state
        val source = state.rooms.firstOrNull { it.activeEffect == RoomEffect.TRAVELING_CINEMA } ?: return state
        sink.emitLazy { RoomTriggered(source.index, source.effect) }
        var rooms = state.rooms
        for ((side, list) in moves) {
            for (move in list) sink.emitLazy { CardMoved(side, move.instanceId, source.index, move.toRoom) }
            rooms = RoomRules.moved(rooms, side, list)
        }
        return state.copy(rooms = rooms)
    }

    private fun place(state: BattleState, side: Side, plan: TurnPlan, config: BattleConfig, sink: EventSink): BattleState {
        if (plan.placements.isEmpty()) return state
        val player = state.player(side)
        var rooms = state.rooms
        var spent = 0
        for (p in plan.placements) {
            val card = player.hand.first { it.instanceId == p.instanceId }
            val room = rooms[p.roomIndex]
            spent += RoomRules.playCost(room.activeEffect, card.def, state.turn, config)
            val seats = room.seats(side)
            val seat = RoomRules.seatFor(room.activeEffect, seats, card.def, p.replaces, config) ?: seats.size
            // Doublure : la carte flop remplacée quitte la partie avant que la nouvelle ne prenne son siège
            if (seat < seats.size) sink.emitLazy { CardRemoved(side, seats[seat].card.instanceId, p.roomIndex) }
            val taken = RoomRules.seatAt(seats, seat, SeatedCard(card, placedTurn = state.turn))
            rooms = rooms.toMutableList().also { it[p.roomIndex] = room.withSeats(side, taken) }
            sink.emitLazy { CardPlaced(side, card.instanceId, p.roomIndex, seat) }
        }
        val placed = plan.placements.mapTo(HashSet()) { it.instanceId }
        val hand = player.hand.filter { it.instanceId !in placed }
        return state.copy(rooms = rooms).withPlayer(side, player.copy(hand = hand, energy = player.energy - spent))
    }

    /**
     * Trois passes : 1) auras, flops et événements de chaque salle ; 2) ATK planétaire (Game of Thrones) ;
     * 3) combat de chaque salle (salle pas encore au combat, Drive-in et Temps figé le sautent).
     */
    private fun resolveRooms(state: BattleState, config: BattleConfig, sink: EventSink): BattleState {
        val n = RoomRules.maxSeats(config)
        val count = state.rooms.size
        val atkA = Array(count) { IntArray(n) }; val pvA = Array(count) { IntArray(n) }
        val atkB = Array(count) { IntArray(n) }; val pvB = Array(count) { IntArray(n) }
        val share = IntArray(n)
        val campA = CampContext.of(state, Side.A)
        val campB = CampContext.of(state, Side.B)
        val fights = BooleanArray(count)
        val flopped = state.rooms.mapIndexed { r, room0 ->
            val effect = room0.activeEffect
            AuraCalculator.compute(room0.seatsA, effect, state.turn, config, atkA[r], pvA[r], opponents = room0.seatsB, roomIndex = room0.index, camp = campA)
            AuraCalculator.compute(room0.seatsB, effect, state.turn, config, atkB[r], pvB[r], opponents = room0.seatsA, roomIndex = room0.index, camp = campB)
            // Contrôle de flop après recalcul des auras ; les flops sortent du combat.
            val a = FlopControl.apply(room0.index, Side.A, room0.seatsA, pvA[r], sink)
            val b = FlopControl.apply(room0.index, Side.B, room0.seatsB, pvB[r], sink)
            val room = room0.copy(seatsA = a, seatsB = b)
            zeroFlops(room.seatsA, atkA[r], pvA[r])
            zeroFlops(room.seatsB, atkB[r], pvB[r])
            emitAuras(room, atkA[r], pvA[r], atkB[r], pvB[r], sink)
            fights[r] = state.turn >= config.combatStartTurnFor(room.activeEffect) && room.activeEffect != RoomEffect.DRIVE_IN &&
                !AbilityResolver.isFrozen(room, state.turn)
            room
        }
        val planetA = planetaryAtk(flopped, Side.A, atkA, fights)
        val planetB = planetaryAtk(flopped, Side.B, atkB, fights)
        val rooms = flopped.mapIndexed { r, room0 ->
            var room = room0
            when {
                state.turn < config.combatStartTurnFor(room.activeEffect) -> {
                    val reason = if (room.activeEffect == RoomEffect.MATINEE && state.turn >= config.combatStartTurn) {
                        CombatSkipReason.MATINEE
                    } else CombatSkipReason.ACT_ONE
                    sink.emitLazy { CombatSkipped(room.index, reason) }
                }
                room.activeEffect == RoomEffect.DRIVE_IN -> sink.emitLazy { CombatSkipped(room.index, CombatSkipReason.DRIVE_IN) }
                !fights[r] -> sink.emitLazy { CombatSkipped(room.index, CombatSkipReason.TEMPS_FIGE) }
                else -> {
                    val extraA = planetA.total - planetA.byRoom[r]
                    val extraB = planetB.total - planetB.byRoom[r]
                    room = CombatResolver.resolveRoom(room, atkA[r], pvA[r], atkB[r], pvB[r], extraA, extraB, config, share, sink)
                }
            }
            room
        }
        return state.copy(rooms = rooms)
    }

    private class Planetary(val byRoom: IntArray, val total: Int)

    /** « Direct planétaire » : ATK des Game of Thrones vivantes des salles où l'on combat, par salle et au total. */
    private fun planetaryAtk(rooms: List<RoomState>, side: Side, atk: Array<IntArray>, fights: BooleanArray): Planetary {
        val byRoom = IntArray(rooms.size)
        var total = 0
        for ((r, room) in rooms.withIndex()) {
            if (!fights[r]) continue
            val seats = room.seats(side)
            for (i in seats.indices) if (AuraCalculator.isActive(seats[i], MythicAbility.DIRECT_PLANETAIRE)) byRoom[r] += atk[r][i]
            total += byRoom[r]
        }
        return Planetary(byRoom, total)
    }

    /** Un flop n'a ni ATK ni PV, sauf The Room (« Flop culte ») qui garde son ATK. */
    private fun zeroFlops(seats: List<SeatedCard>, atk: IntArray, pv: IntArray) {
        for (i in seats.indices) if (seats[i].flopped) {
            if (!CombatResolver.isFlopCulte(seats[i])) atk[i] = 0
            pv[i] = 0
        }
    }

    private fun emitAuras(
        room: RoomState, atkA: IntArray, pvA: IntArray, atkB: IntArray, pvB: IntArray, sink: EventSink,
    ) {
        if (!sink.wantsEvents) return
        for (side in Side.entries) {
            val seats = room.seats(side)
            val atk = if (side == Side.A) atkA else atkB
            val pv = if (side == Side.A) pvA else pvB
            for (i in seats.indices) {
                val s = seats[i]
                if (s.flopped || s.card.def !is FilmDef) continue
                sink.emit(AuraComputed(room.index, side, s.card.instanceId, atk[i], pv[i], s.damage))
            }
        }
    }

    /** Salles imposées à leur position ; les autres sont tirées parmi les effets restants. */
    private fun withForced(drawn: List<RoomEffect>, config: BattleConfig, random: Random): List<RoomEffect> {
        val others = config.enabledRoomEffects.sortedBy { it.ordinal }.filter { it !in config.forcedRooms }.shuffled(random)
        var next = 0
        return drawn.mapIndexed { i, fallback -> config.forcedRooms.getOrNull(i) ?: others.getOrNull(next++) ?: fallback }
    }

    private fun drawRoomEffects(config: BattleConfig, random: Random): List<RoomEffect> {
        val pool = config.enabledRoomEffects.sortedBy { it.ordinal }
        require(pool.isNotEmpty()) { "aucun effet de salle activé" }
        return when {
            pool.size == 1 -> List(config.roomCount) { pool[0] }
            pool.size >= config.roomCount -> pool.shuffled(random).take(config.roomCount)
            else -> List(config.roomCount) { pool[random.nextInt(pool.size)] }
        }
    }
}
