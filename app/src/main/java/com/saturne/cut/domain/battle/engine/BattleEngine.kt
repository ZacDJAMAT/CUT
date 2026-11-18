package com.saturne.cut.domain.battle.engine

import com.saturne.cut.domain.battle.model.*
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
        val effects = drawRoomEffects(config, random)
        val rooms = effects.mapIndexed { i, e -> RoomState(i, e, revealed = false, seatsA = emptyList(), seatsB = emptyList()) }
        val hand = config.startingHandSize
        val a = PlayerState(shuffledA.drop(hand), shuffledA.take(hand), 0)
        val b = PlayerState(shuffledB.drop(hand), shuffledB.take(hand), 0)
        a.hand.forEach { c -> sink.emitLazy { CardDrawn(Side.A, c.instanceId) } }
        b.hand.forEach { c -> sink.emitLazy { CardDrawn(Side.B, c.instanceId) } }
        return BattleState(0, TurnPhase.IDLE, a, b, rooms, null)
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
        for (side in Side.entries) {
            val energy = config.energyAt(turn)
            sink.emitLazy { EnergySet(side, energy) }
            next = next.withPlayer(side, draw(next.player(side), side, config, sink).copy(energy = energy))
        }
        return next
    }

    /** Résout un tour : pose simultanée, auras, flops, combat (selon l'acte), et au dernier tour capture et victoire. */
    fun resolveTurn(
        state: BattleState, planA: TurnPlan, planB: TurnPlan, config: BattleConfig, sink: EventSink = NoOpSink,
    ): TurnResolution {
        check(state.phase == TurnPhase.PLANNING) { "resolveTurn impossible en phase ${state.phase}" }
        MoveValidator.validate(state, Side.A, planA, config)?.let { return TurnResolution.Rejected(Side.A, it) }
        MoveValidator.validate(state, Side.B, planB, config)?.let { return TurnResolution.Rejected(Side.B, it) }

        var st = place(state, Side.A, planA, sink)
        st = place(st, Side.B, planB, sink)
        sink.emitLazy { CardsRevealed(st.turn) }
        st = resolveRooms(st, config, sink)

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

    private fun draw(p: PlayerState, side: Side, config: BattleConfig, sink: EventSink): PlayerState = when {
        p.hand.size >= config.maxHandSize -> {
            sink.emitLazy { DrawSkipped(side, DrawSkipReason.HAND_FULL) }
            p
        }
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

    private fun place(state: BattleState, side: Side, plan: TurnPlan, sink: EventSink): BattleState {
        if (plan.placements.isEmpty()) return state
        val player = state.player(side)
        var rooms = state.rooms
        var spent = 0
        for (p in plan.placements) {
            val card = player.hand.first { it.instanceId == p.instanceId }
            spent += card.def.cost
            val room = rooms[p.roomIndex]
            val seat = room.seats(side).size
            rooms = rooms.toMutableList().also { it[p.roomIndex] = room.withSeats(side, room.seats(side) + SeatedCard(card, placedTurn = state.turn)) }
            sink.emitLazy { CardPlaced(side, card.instanceId, p.roomIndex, seat) }
        }
        val placed = plan.placements.mapTo(HashSet()) { it.instanceId }
        val hand = player.hand.filter { it.instanceId !in placed }
        return state.copy(rooms = rooms).withPlayer(side, player.copy(hand = hand, energy = player.energy - spent))
    }

    private fun resolveRooms(state: BattleState, config: BattleConfig, sink: EventSink): BattleState {
        val n = config.seatsPerSide
        val atkA = IntArray(n); val pvA = IntArray(n); val atkB = IntArray(n); val pvB = IntArray(n)
        val share = IntArray(n)
        val rooms = state.rooms.map { room0 ->
            val effect = room0.activeEffect
            AuraCalculator.compute(room0.seatsA, effect, state.turn, config, atkA, pvA, opponents = room0.seatsB)
            AuraCalculator.compute(room0.seatsB, effect, state.turn, config, atkB, pvB, opponents = room0.seatsA)
            // Contrôle de flop après recalcul des auras ; les flops sortent du combat.
            val a = FlopControl.apply(room0.index, Side.A, room0.seatsA, pvA, sink)
            val b = FlopControl.apply(room0.index, Side.B, room0.seatsB, pvB, sink)
            var room = room0.copy(seatsA = a, seatsB = b)
            zeroFlops(room.seatsA, atkA, pvA)
            zeroFlops(room.seatsB, atkB, pvB)
            emitAuras(room, state.turn, atkA, pvA, atkB, pvB, sink)
            when {
                state.turn < config.combatStartTurn -> sink.emitLazy { CombatSkipped(room.index, CombatSkipReason.ACT_ONE) }
                effect == RoomEffect.DRIVE_IN -> sink.emitLazy { CombatSkipped(room.index, CombatSkipReason.DRIVE_IN) }
                else -> room = CombatResolver.resolveRoom(room, atkA, pvA, atkB, pvB, config, share, sink)
            }
            room
        }
        return state.copy(rooms = rooms)
    }

    private fun zeroFlops(seats: List<SeatedCard>, atk: IntArray, pv: IntArray) {
        for (i in seats.indices) if (seats[i].flopped) { atk[i] = 0; pv[i] = 0 }
    }

    private fun emitAuras(
        room: RoomState, turn: Int, atkA: IntArray, pvA: IntArray, atkB: IntArray, pvB: IntArray, sink: EventSink,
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
