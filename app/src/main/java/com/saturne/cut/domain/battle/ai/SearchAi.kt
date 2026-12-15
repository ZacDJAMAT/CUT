package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** Paramètres du boss 5 (CineClap/05-architecture/plan-ia-boss.md, lot 3). Valeurs [PROVISOIRE]. */
data class SearchConfig(
    /** Parties simulées par tour, toutes branches confondues. */
    val rollouts: Int = 200,
    /** Coups gardés après un premier tri à un tour. */
    val candidates: Int = 24,
    /** Étapes d'élimination : à chacune, la moitié des coups restants est écartée. */
    val stages: Int = 4,
    val maxPlans: Int = 1_500,
    val maxPerSubset: Int = 81,
)

/**
 * Recherche sur plusieurs tours, loyale : à partir de la seule [PlayerView], elle imagine des mondes possibles (main et pioche
 * adverses tirées des cartes encore imaginables par [OpponentModel], ordre de sa propre pioche mélangé), puis juge chacun de
 * ses meilleurs coups en jouant la partie jusqu'à la fin dans ces mondes, avec [ownPolicy] pour elle et [responders] pour
 * l'adversaire. Les mêmes mondes jugent tous les coups ; les moins bons sont écartés par moitiés.
 */
class SearchAi(
    private val config: SearchConfig = SearchConfig(),
    private val ownPolicy: BattleAi = StrategistAi(),
    /** L'adversaire imaginé joue aussi bien que l'IA stratège complète : mesuré, c'est ce qui rapporte le plus (journal 2026-12-15). */
    private val responders: List<BattleAi> = listOf(StrategistAi()),
    private val rolloutConfig: RolloutConfig = RolloutConfig(),
) : BattleAi {
    private val evaluator = RolloutEvaluator(rolloutConfig)
    private val fallback = StrategistAi(StrategistAiConfig(opponentSamples = 0))

    override val handlesMoves: Boolean get() = true

    override fun chooseRushes(view: PlayerView, random: Random): Int? = fallback.chooseRushes(view, random)

    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val base = view.hypotheticalState()
        val space = PlanSpace(view, base, config.maxPlans, config.maxPerSubset)
        val all = space.moveSets().flatMap { moves -> space.plans(moves, random) }.distinct()
        val ranked = all.map { it to quick(base, it, view) }.filter { it.second > Double.NEGATIVE_INFINITY }
            .sortedByDescending { it.second }.take(config.candidates).map { it.first }
        if (ranked.size <= 1) return ranked.firstOrNull() ?: TurnPlan.EMPTY
        val model = OpponentModel(view)
        val sums = DoubleArray(ranked.size)
        val counts = IntArray(ranked.size)
        var alive = ranked.indices.toList()
        var done = 0
        for (stage in 0 until config.stages) {
            if (stage > 0) alive = alive.sortedByDescending { sums[it] / counts[it] }.take((alive.size / 2).coerceAtLeast(1))
            if (alive.size == 1) break
            val samples = (config.rollouts / config.stages / alive.size).coerceAtLeast(1)
            for (j in done until done + samples) {
                // Un monde par numéro d'essai : tous les coups restants y sont jugés
                val world = world(view, base, model, Random(random.nextLong() xor (j * WORLD_MIX)))
                for (k in alive) { sums[k] += rollout(world, ranked[k], view, j); counts[k]++ }
            }
            done += samples
        }
        return ranked[alive.maxByOrNull { sums[it] / counts[it] }!!]
    }

    private fun world(view: PlayerView, base: BattleState, model: OpponentModel, random: Random): BattleState {
        val other = view.side.opponent
        val (hand, deck) = model.sampleWorld(random)
        return base
            .withPlayer(view.side, base.player(view.side).copy(deck = view.ownDeck.shuffled(random)))
            .withPlayer(other, base.player(other).copy(hand = hand, deck = deck, energy = view.config.energyAt(view.turn)))
    }

    private fun quick(base: BattleState, plan: TurnPlan, view: PlayerView): Double {
        val (a, b) = if (view.side == Side.A) plan to TurnPlan.EMPTY else TurnPlan.EMPTY to plan
        val r = BattleEngine.resolveTurn(base, a, b, view.config) as? TurnResolution.Resolved ?: return Double.NEGATIVE_INFINITY
        return evaluator.evaluate(r.state, view.side, view.config, false)
    }

    /** 1 si la partie jouée jusqu'au bout après [plan] est gagnée, 0,5 si égalité. */
    private fun rollout(world: BattleState, plan: TurnPlan, view: PlayerView, index: Int): Double {
        val side = view.side
        val other = side.opponent
        val config = view.config
        val opponent = responders[index % responders.size]
        val random = Random(index * 7919L + 1)
        val first = opponent.plan(PlayerView.of(world, other, config), random)
        var state = resolve(world, side, plan, first, config) ?: return 0.0
        while (state.outcome == null) {
            state = BattleEngine.beginTurn(state, config)
            state = ownPolicy.takeRushes(state, side, config, random)
            state = opponent.takeRushes(state, other, config, random)
            val mine = withMoves(ownPolicy, ownPolicy.plan(PlayerView.of(state, side, config), random), state, side, config)
            val theirs = withMoves(opponent, opponent.plan(PlayerView.of(state, other, config), random), state, other, config)
            state = resolve(state, side, mine, theirs, config) ?: return 0.0
        }
        return when (val o = state.outcome) {
            is GameOutcome.Win -> if (o.winner == side) 1.0 else 0.0
            else -> 0.5
        }
    }

    private fun withMoves(ai: BattleAi, plan: TurnPlan, state: BattleState, side: Side, config: BattleConfig) =
        if (ai.handlesMoves) plan else TravelMoves.addTo(plan, state, side, config)

    private fun resolve(state: BattleState, side: Side, mine: TurnPlan, theirs: TurnPlan, config: BattleConfig): BattleState? {
        val (a, b) = if (side == Side.A) mine to theirs else theirs to mine
        return (BattleEngine.resolveTurn(state, a, b, config) as? TurnResolution.Resolved)?.state
    }

    private companion object { const val WORLD_MIX = -7046029254386353131L }
}
