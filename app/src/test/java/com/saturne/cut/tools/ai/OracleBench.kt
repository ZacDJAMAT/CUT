package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.ai.TravelMoves
import com.saturne.cut.domain.battle.ai.takeRushes
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import java.util.concurrent.Executors
import kotlin.math.log10
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Plafond de chance (CineClap/05-architecture/plan-ia-boss.md, lot 0) : une IA qui triche, pour mesurer ce que l'information
 * seule peut rapporter. Elle lit la vraie main adverse ([truth]) ; le jeu des vrais boss, lui, reste loyal.
 * Un seul tour d'avance : la pioche adverse n'est pas utilisée (la recherche actuelle ne regarde pas plus loin).
 */
interface Omniscient {
    /** Partie vue en entier, posée par la boucle de jeu avant chaque décision. */
    var truth: BattleState?
}

class OracleAi private constructor(private val side: Side, private val inner: StrategistAi) : BattleAi, Omniscient {
    override var truth: BattleState? = null

    override val handlesMoves: Boolean get() = true
    override fun plan(view: PlayerView, random: Random): TurnPlan = inner.plan(view, random)
    override fun chooseRushes(view: PlayerView, random: Random): Int? = inner.chooseRushes(view, random)

    companion object {
        /** Niveau « main connue » ([opponent] null : l'adversaire joue comme les IA imaginées) ou « main et IA connues ». */
        fun create(side: Side, opponent: BattleAi?, samples: Int = 3): OracleAi {
            lateinit var oracle: OracleAi
            val config = StrategistAiConfig(opponentSamples = samples)
            val hands = { _: PlayerView, count: Int, _: Random -> List(count) { oracle.truth!!.player(side.opponent).hand } }
            val inner = if (opponent == null) StrategistAi(config, handSource = hands)
            else StrategistAi(config, responders = listOf(opponent), handSource = hands)
            oracle = OracleAi(side, inner)
            return oracle
        }
    }
}

object OracleBench {
    /** [elo] : écart d'Elo du score [s] (0 < s < 1), borné à ±800. */
    fun elo(s: Double): Double = if (s <= 0.0) -800.0 else if (s >= 1.0) 800.0 else (-400 * log10(1 / s - 1)).coerceIn(-800.0, 800.0)

    private fun play(
        deckA: List<CardDef>, deckB: List<CardDef>, aiA: BattleAi, aiB: BattleAi, config: BattleConfig, seed: Long,
    ): BattleState {
        val randomA = Random(seed * 31 + 1)
        val randomB = Random(seed * 31 + 2)
        var state = BattleEngine.newGame(deckA, deckB, config, Random(seed))
        repeat(config.turns) {
            state = BattleEngine.beginTurn(state, config)
            (aiA as? Omniscient)?.truth = state
            (aiB as? Omniscient)?.truth = state
            state = aiA.takeRushes(state, Side.A, config, randomA)
            state = aiB.takeRushes(state, Side.B, config, randomB)
            (aiA as? Omniscient)?.truth = state
            (aiB as? Omniscient)?.truth = state
            fun planOf(side: Side, ai: BattleAi, random: Random): TurnPlan {
                val plan = ai.plan(PlayerView.of(state, side, config), random)
                return if (ai.handlesMoves) plan else TravelMoves.addTo(plan, state, side, config)
            }
            val planA = planOf(Side.A, aiA, randomA)
            val planB = planOf(Side.B, aiB, randomB)
            state = when (val r = BattleEngine.resolveTurn(state, planA, planB, config)) {
                is TurnResolution.Resolved -> r.state
                is TurnResolution.Rejected -> error("plan illégal (graine $seed, camp ${r.side}) : ${r.error}")
            }
        }
        return state
    }

    /**
     * Score de l'IA créée par [mine] contre celle de [theirs] sur [pairs] paires de decks (decks échangés, camps échangés :
     * 4 parties par paire). Les fabriques reçoivent le camp de l'IA, car un oracle doit le connaître.
     */
    fun duel(
        decks: AiBenchDecks, mine: (Side) -> BattleAi, theirs: (Side) -> BattleAi, config: BattleConfig, pairs: Int, baseSeed: Long,
        /** Les deux decks d'une paire ; par défaut deux decks de banc tirés au hasard. */
        deckPair: (Random) -> Pair<List<CardDef>, List<CardDef>> = { r -> decks.drawBattle(r).let { it to decks.drawBattle(r) } },
    ): DuelResult {
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        try {
            val jobs = (0 until pairs).map { p ->
                pool.submit<DoubleArray> {
                    val random = Random(baseSeed + p)
                    val (x, y) = deckPair(random)
                    val scores = ArrayList<Double>()
                    for ((a, b) in listOf(x to y, y to x)) for (side in Side.entries) {
                        val seed = baseSeed + p * 1_000L
                        val me = mine(side)
                        val them = theirs(side.opponent)
                        val end = if (side == Side.A) play(a, b, me, them, config, seed) else play(b, a, them, me, config, seed)
                        scores += when (val o = end.outcome) {
                            is GameOutcome.Win -> if (o.winner == side) 1.0 else 0.0
                            is GameOutcome.Draw -> 0.5
                            null -> error("partie sans résultat (graine $seed)")
                        }
                    }
                    scores.toDoubleArray()
                }
            }
            val pairScores = jobs.map { it.get().average() }
            val mean = pairScores.average()
            val variance = if (pairs < 2) 0.0 else pairScores.sumOf { (it - mean) * (it - mean) } / (pairs - 1)
            return DuelResult(mean, 1.96 * sqrt(variance / pairs), pairs * 4, emptyMap())
        } finally {
            pool.shutdown()
        }
    }
}
