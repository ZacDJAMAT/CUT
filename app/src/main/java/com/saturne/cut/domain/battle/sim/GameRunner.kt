package com.saturne.cut.domain.battle.sim

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.takeRushes
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.NoOpSink
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.Side
import kotlin.random.Random

/** Joue une partie complète. Graines distinctes : moteur = seed, IA A = seed*31+1, IA B = seed*31+2. */
object GameRunner {
    fun play(
        deckA: List<CardDef>, deckB: List<CardDef>, aiA: BattleAi, aiB: BattleAi,
        config: BattleConfig, seed: Long, sink: EventSink = NoOpSink,
    ): BattleState {
        val randomA = Random(seed * 31 + 1)
        val randomB = Random(seed * 31 + 2)
        var state = BattleEngine.newGame(deckA, deckB, config, Random(seed), sink)
        repeat(config.turns) {
            state = BattleEngine.beginTurn(state, config, sink)
            state = aiA.takeRushes(state, Side.A, config, randomA, sink)
            state = aiB.takeRushes(state, Side.B, config, randomB, sink)
            val planA = aiA.plan(PlayerView.of(state, Side.A, config), randomA)
            val planB = aiB.plan(PlayerView.of(state, Side.B, config), randomB)
            state = when (val r = BattleEngine.resolveTurn(state, planA, planB, config, sink)) {
                is TurnResolution.Resolved -> r.state
                is TurnResolution.Rejected -> error("plan illégal de l'IA ${r.side} : ${r.error}")
            }
        }
        return state
    }
}
