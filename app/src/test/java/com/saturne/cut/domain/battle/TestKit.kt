package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.NoOpSink
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/** Outils de construction d'états pour les tests (hors règles). */
internal object Kit {
    val config = BattleConfig()

    fun film(
        id: String, atk: Int, pv: Int, cost: Int = 1,
        rarity: CardRarity = CardRarity.COMMON, kind: CardKind = CardKind.MOVIE, sagaId: Int? = null,
    ) = FilmDef(id, id, rarity, cost, kind, atk, pv, sagaId)

    fun actor(id: String, bonus: Int, cost: Int = 1, links: Set<String> = emptySet()) =
        PersonDef(id, id, CardRarity.COMMON, cost, CardKind.ACTOR, bonus, links)

    fun director(id: String, bonus: Int, cost: Int = 1, links: Set<String> = emptySet()) =
        PersonDef(id, id, CardRarity.COMMON, cost, CardKind.DIRECTOR, bonus, links)

    fun card(instanceId: Int, def: CardDef) = CardInstance(instanceId, def)

    fun seat(instanceId: Int, def: CardDef, damage: Int = 0, flopped: Boolean = false) =
        SeatedCard(CardInstance(instanceId, def), damage, flopped)

    fun room(
        index: Int,
        a: List<SeatedCard> = emptyList(),
        b: List<SeatedCard> = emptyList(),
        effect: RoomEffect = RoomEffect.NEUTRAL,
        revealed: Boolean = true,
    ) = RoomState(index, effect, revealed, a, b)

    /** Complète à 3 salles neutres révélées. */
    fun state(
        turn: Int,
        rooms: List<RoomState> = emptyList(),
        handA: List<CardInstance> = emptyList(),
        handB: List<CardInstance> = emptyList(),
        deckA: List<CardInstance> = emptyList(),
        deckB: List<CardInstance> = emptyList(),
        energyA: Int = turn,
        energyB: Int = turn,
    ): BattleState {
        val full = (0 until 3).map { i -> rooms.firstOrNull { it.index == i } ?: room(i) }
        return BattleState(
            turn = turn,
            phase = TurnPhase.PLANNING,
            playerA = PlayerState(deckA, handA, energyA),
            playerB = PlayerState(deckB, handB, energyB),
            rooms = full,
            outcome = null,
        )
    }

    fun resolved(r: TurnResolution): BattleState = (r as TurnResolution.Resolved).state

    fun resolve(
        state: BattleState,
        planA: TurnPlan = TurnPlan.EMPTY,
        planB: TurnPlan = TurnPlan.EMPTY,
        cfg: BattleConfig = config,
        sink: EventSink = NoOpSink,
    ): BattleState = resolved(BattleEngine.resolveTurn(state, planA, planB, cfg, sink))

    /** Résout le tour courant puis ouvre le suivant. */
    fun advance(state: BattleState, cfg: BattleConfig = config, sink: EventSink = NoOpSink): BattleState =
        BattleEngine.beginTurn(resolve(state, cfg = cfg, sink = sink), cfg, sink)

    fun plan(vararg p: Pair<Int, Int>) = TurnPlan(p.map { PlaceCard(it.first, it.second) })

    fun seats(state: BattleState, room: Int, side: Side) = state.rooms[room].seats(side)
}

internal class ListSinkHelper {
    val sink = com.saturne.cut.domain.battle.engine.ListSink()
    inline fun <reified T : BattleEvent> of() = sink.events.filterIsInstance<T>()
}
