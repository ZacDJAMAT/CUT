package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.PlanSpace
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.RolloutEvaluator
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.ai.TravelMoves
import com.saturne.cut.domain.battle.ai.hypotheticalState
import com.saturne.cut.domain.battle.ai.takeRushes
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/**
 * Plafond de chance, version longue (plan-ia-boss.md, lot 0) : l'oracle connaît toute la partie (mains, pioches, ordre) et
 * la façon de jouer de l'adversaire. Le moteur étant déterministe après `newGame`, il juge chaque coup en jouant la partie
 * jusqu'à sa fin, plusieurs fois ([budget] parties simulées par tour), et garde le coup qui gagne le plus souvent.
 * Pré-sélection des [candidates] meilleurs coups à un tour, puis élimination par moitiés (les mêmes graines pour tous).
 * Le jeu des deux camps dans les parties simulées : [ownPolicy] pour lui, [opponent] pour l'adversaire.
 */
class DeepOracleAi(
    private val side: Side,
    private val opponent: BattleAi,
    private val ownPolicy: BattleAi = StrategistAi(StrategistAiConfig(opponentSamples = 0)),
    private val budget: Int = 200,
    private val candidates: Int = 24,
) : BattleAi, Omniscient {
    override var truth: BattleState? = null
    override val handlesMoves: Boolean get() = true
    private val evaluator = RolloutEvaluator()
    private val fallback = StrategistAi(StrategistAiConfig(opponentSamples = 0))

    override fun chooseRushes(view: PlayerView, random: Random): Int? = fallback.chooseRushes(view, random)

    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val truth = truth ?: error("partie non fournie")
        val config = view.config
        val base = view.hypotheticalState()
        val space = PlanSpace(view, base, 1_500, 81)
        val all = space.moveSets().flatMap { moves -> space.plans(moves, random) }.distinct()
        val ranked = all.map { it to quick(base, it, view, config) }.filter { it.second > Double.NEGATIVE_INFINITY }
            .sortedByDescending { it.second }.take(candidates).map { it.first }
        if (ranked.size <= 1) return ranked.firstOrNull() ?: TurnPlan.EMPTY
        val sums = DoubleArray(ranked.size)
        val counts = IntArray(ranked.size)
        val seedBase = random.nextLong()
        var alive = ranked.indices.toList()
        var done = 0
        var perStage = (budget / (STAGES * ranked.size)).coerceAtLeast(1)
        repeat(STAGES) { stage ->
            val n = if (stage == 0) alive.size else (alive.size / 2).coerceAtLeast(1)
            if (stage > 0) alive = alive.sortedByDescending { sums[it] / counts[it] }.take(n)
            val samples = (budget / STAGES / alive.size).coerceAtLeast(1)
            for (k in alive) for (j in 0 until samples) {
                sums[k] += rollout(truth, ranked[k], seedBase + done + j, config)
                counts[k]++
            }
            done += samples
            if (alive.size == 1) return ranked[alive[0]]
        }
        return ranked[alive.maxByOrNull { sums[it] / counts[it] }!!]
    }

    private fun quick(base: BattleState, plan: TurnPlan, view: PlayerView, config: BattleConfig): Double {
        val (a, b) = if (side == Side.A) plan to TurnPlan.EMPTY else TurnPlan.EMPTY to plan
        val r = BattleEngine.resolveTurn(base, a, b, config) as? TurnResolution.Resolved ?: return Double.NEGATIVE_INFINITY
        return evaluator.evaluate(r.state, side, config, false)
    }

    /** 1 si l'oracle gagne la partie jouée jusqu'au bout après [plan], 0,5 si égalité. */
    private fun rollout(start: BattleState, plan: TurnPlan, seed: Long, config: BattleConfig): Double {
        val randOpp = Random(seed * 31 + 1)
        val randMe = Random(seed * 31 + 2)
        val other = side.opponent
        val oppPlan = opponent.plan(PlayerView.of(start, other, config), randOpp).let { fix(it, opponent, start, other, config) }
        var state = resolve(start, plan, oppPlan, config) ?: return 0.0
        while (state.outcome == null) {
            state = BattleEngine.beginTurn(state, config)
            state = ownPolicy.takeRushes(state, side, config, randMe)
            state = opponent.takeRushes(state, other, config, randOpp)
            val mine = fix(ownPolicy.plan(PlayerView.of(state, side, config), randMe), ownPolicy, state, side, config)
            val theirs = fix(opponent.plan(PlayerView.of(state, other, config), randOpp), opponent, state, other, config)
            state = resolve(state, mine, theirs, config) ?: return 0.0
        }
        return when (val o = state.outcome) {
            is GameOutcome.Win -> if (o.winner == side) 1.0 else 0.0
            else -> 0.5
        }
    }

    private fun fix(plan: TurnPlan, ai: BattleAi, state: BattleState, who: Side, config: BattleConfig) =
        if (ai.handlesMoves) plan else TravelMoves.addTo(plan, state, who, config)

    private fun resolve(state: BattleState, mine: TurnPlan, theirs: TurnPlan, config: BattleConfig): BattleState? {
        val (a, b) = if (side == Side.A) mine to theirs else theirs to mine
        return (BattleEngine.resolveTurn(state, a, b, config) as? TurnResolution.Resolved)?.state
    }

    private companion object { const val STAGES = 4 }
}
