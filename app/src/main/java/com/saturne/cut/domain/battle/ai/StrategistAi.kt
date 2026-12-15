package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.random.Random

/** Paramètres de la nouvelle IA (CineClap/05-architecture/plan-ia.md). */
data class StrategistAiConfig(
    /** Coups essayés au plus par combinaison de déplacements. */
    val maxPlans: Int = 1_500,
    /** Répartitions essayées au plus pour un même groupe de cartes. */
    val maxPerSubset: Int = 81,
    /** Combinaisons de déplacements gardées pour y ajouter des poses, en plus de « ne rien déplacer ». */
    val keptMoveSets: Int = 3,
    val rollout: RolloutConfig = RolloutConfig(),
    /** Prime par point de coût posé : à estimation égale ou presque, mieux vaut jouer que garder. */
    val spendWeight: Double = 0.005,
    /** Mains adverses imaginées à chaque tour (0 : l'adversaire est supposé passer). */
    val opponentSamples: Int = 9,
    /** Meilleurs coups, adversaire passif, réexaminés face aux réponses imaginées. */
    val shortlist: Int = 60,
    /** Probabilité de jouer un des [errorChoices] coups suivants au lieu du meilleur : une erreur, jamais un coup absurde. */
    val errorRate: Double = 0.0,
    val errorChoices: Int = 4,
)

/**
 * IA qui sait faire toutes les actions d'un joueur (voir [PlanSpace]) : chaque coup est essayé avec le moteur et noté par
 * [RolloutEvaluator], qui joue la fin de partie. Les meilleurs sont ensuite confrontés aux réponses de mains adverses
 * imaginées ([OpponentModel]). N'utilise que la [PlayerView].
 */
class StrategistAi(
    private val config: StrategistAiConfig = StrategistAiConfig(),
    /**
     * Façons dont l'adversaire imaginé joue sa main, employées à tour de rôle d'une main à l'autre : un joueur ne suit pas
     * une seule méthode.
     */
    private val responders: List<BattleAi> = defaultResponders(),
    /** Mains adverses essayées, d'après la vue : par défaut imaginées ([OpponentModel]) ; le banc d'essai y met les vraies. */
    private val handSource: (PlayerView, Int, Random) -> List<List<CardInstance>> =
        { view, count, random -> OpponentModel(view).sampleHands(count, random) },
) : BattleAi {
    private val evaluator = RolloutEvaluator(config.rollout)

    override val handlesMoves: Boolean get() = true

    override fun plan(view: PlayerView, random: Random): TurnPlan = search(view, random, config.errorRate).first

    /** La carte qui permet le meilleur coup ce tour-ci ; la plus chère à égalité. */
    override fun chooseRushes(view: PlayerView, random: Random): Int? = view.rushes
        .map { card -> card to search(view.copy(hand = view.hand + card, rushes = emptyList()), random, errorRate = 0.0).second }
        .maxWithOrNull(compareBy<Pair<CardInstance, Double>> { it.second }.thenBy { it.first.def.cost })
        ?.first?.instanceId

    private fun search(view: PlayerView, random: Random, errorRate: Double): Pair<TurnPlan, Double> {
        val base = view.hypotheticalState()
        val space = PlanSpace(view, base, config.maxPlans, config.maxPerSubset)
        var moveSets = space.moveSets()
        if (moveSets.size > config.keptMoveSets + 1) {
            val ranked = moveSets.sortedByDescending { score(base, TurnPlan(emptyList(), moves = it), view) }
            moveSets = (listOf(emptyList<MoveCard>()) + ranked.take(config.keptMoveSets)).distinct()
        }
        var candidates: List<Pair<TurnPlan, Double>> =
            moveSets.flatMap { moves -> space.plans(moves, random).map { it to score(base, it, view) } }
        if (config.opponentSamples > 0) candidates = anticipate(base, candidates, view, random)
        if (errorRate > 0 && candidates.size > 1 && random.nextDouble() < errorRate) {
            val ranked = candidates.sortedByDescending { it.second }
            return ranked[1 + random.nextInt(minOf(config.errorChoices, ranked.size - 1))]
        }
        var best = TurnPlan.EMPTY
        var bestScore = Double.NEGATIVE_INFINITY
        var ties = 0
        for ((plan, s) in candidates) {
            if (s > bestScore + EPS) {
                best = plan; bestScore = s; ties = 1
            } else if (s > bestScore - EPS) {
                ties++
                if (random.nextInt(ties) == 0) best = plan
            }
        }
        return best to bestScore
    }

    private class Reply(val state: BattleState, val plan: TurnPlan)

    /**
     * Réponses imaginées : chaque main possible joue le tour sans connaître le coup de l'IA (les poses sont simultanées),
     * avec l'IA tactique. Les mêmes réponses jugent tous les coups.
     */
    private fun replies(base: BattleState, view: PlayerView, random: Random): List<Reply> {
        val other = view.side.opponent
        return handSource(view, config.opponentSamples, random).mapIndexed { i, hand ->
            val state = base.withPlayer(other, base.player(other).copy(hand = hand, energy = view.config.energyAt(view.turn)))
            Reply(state, responders[i % responders.size].plan(PlayerView.of(state, other, view.config), random))
        }
    }

    private fun anticipate(
        base: BattleState, candidates: List<Pair<TurnPlan, Double>>, view: PlayerView, random: Random,
    ): List<Pair<TurnPlan, Double>> {
        val replies = replies(base, view, random)
        return candidates.sortedByDescending { it.second }.take(config.shortlist).map { (plan, _) ->
            plan to replies.sumOf { score(it.state, plan, view, it.plan) } / replies.size
        }
    }

    private fun score(base: BattleState, plan: TurnPlan, view: PlayerView, reply: TurnPlan? = null): Double {
        val side = view.side
        val other = reply ?: TurnPlan.EMPTY
        val (planA, planB) = if (side == Side.A) plan to other else other to plan
        val resolved = when (val r = BattleEngine.resolveTurn(base, planA, planB, view.config)) {
            is TurnResolution.Resolved -> r.state
            is TurnResolution.Rejected -> return Double.NEGATIVE_INFINITY
        }
        var spent = 0
        for (p in plan.placements) spent += view.hand.first { it.instanceId == p.instanceId }.def.cost
        return evaluator.evaluate(resolved, side, view.config, reply != null) + config.spendWeight * spent
    }

    private companion object {
        const val EPS = 1e-9

        /** L'IA tactique, la gloutonne et cette IA sans anticipation. */
        fun defaultResponders(): List<BattleAi> =
            listOf(SmartAi(), GreedyAi(), StrategistAi(StrategistAiConfig(opponentSamples = 0), emptyList()))
    }
}
