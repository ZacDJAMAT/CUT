package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.TravelMoves
import com.saturne.cut.domain.battle.ai.takeRushes
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import java.util.concurrent.Executors
import kotlin.math.sqrt
import kotlin.random.Random

/** Score d'une IA sur un ensemble de parties : une victoire vaut 1, une égalité 0,5. */
class Tally {
    var games = 0; private set
    private var points = 0.0
    fun add(score: Double, count: Int = 1) { points += score; games += count }
    val score: Double get() = if (games == 0) 0.0 else points / games
}

/** [margin] : demi-intervalle à 95 %, calculé entre paires de decks (les parties d'une même paire se ressemblent). */
data class DuelResult(val score: Double, val margin: Double, val games: Int, val byRoom: Map<RoomEffect, Tally>)

object AiBench {
    /**
     * Une partie, jouée comme dans l'app (`BattleTurnRunner`) : Rushes choisis dès l'ouverture du tour et, pour une IA qui ne
     * les gère pas, déplacements du Cinéma Ambulant ajoutés au plan.
     */
    fun play(deckA: List<CardDef>, deckB: List<CardDef>, aiA: BattleAi, aiB: BattleAi, config: BattleConfig, seed: Long): BattleState {
        val randomA = Random(seed * 31 + 1)
        val randomB = Random(seed * 31 + 2)
        var state = BattleEngine.newGame(deckA, deckB, config, Random(seed))
        repeat(config.turns) {
            state = BattleEngine.beginTurn(state, config)
            state = aiA.takeRushes(state, Side.A, config, randomA)
            state = aiB.takeRushes(state, Side.B, config, randomB)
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
     * [ai] contre [opponent] sur [pairs] paires de decks. Chaque paire est jouée dans les deux attributions de decks et les
     * deux camps (4 parties par graine) : ni le deck ni le camp n'avantagent une IA. Déterministe, parallèle par paire.
     */
    fun duel(
        decks: AiBenchDecks, ai: BattleAi, opponent: BattleAi, config: BattleConfig, pairs: Int, seeds: Int = 1, baseSeed: Long = 40_000L,
        /** Si donnés, chaque IA garde son propre type de deck au lieu d'échanger les decks. */
        ownDecks: Pair<(Random) -> List<CardDef>, (Random) -> List<CardDef>>? = null,
    ): DuelResult {
        class Game(val score: Double, val rooms: List<RoomEffect>)
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        try {
            val jobs = (0 until pairs).map { p ->
                pool.submit<List<Game>> {
                    val random = Random(baseSeed + p)
                    val x = ownDecks?.first?.invoke(random) ?: decks.drawBattle(random)
                    val y = ownDecks?.second?.invoke(random) ?: decks.drawBattle(random)
                    val games = ArrayList<Game>()
                    for (s in 0 until seeds) {
                        val seed = baseSeed + p * 1_000L + s
                        val attributions = if (ownDecks == null) listOf(x to y, y to x) else listOf(x to y)
                        for ((mine, theirs) in attributions) for (side in Side.entries) {
                            val end = if (side == Side.A) play(mine, theirs, ai, opponent, config, seed)
                            else play(theirs, mine, opponent, ai, config, seed)
                            val score = when (val o = end.outcome) {
                                is GameOutcome.Win -> if (o.winner == side) 1.0 else 0.0
                                is GameOutcome.Draw -> 0.5
                                null -> error("partie sans résultat (graine $seed)")
                            }
                            games += Game(score, end.rooms.map { it.effect })
                        }
                    }
                    games
                }
            }
            val total = Tally()
            val byRoom = HashMap<RoomEffect, Tally>()
            val pairScores = DoubleArray(pairs)
            for ((p, job) in jobs.withIndex()) {
                val games = job.get()
                pairScores[p] = games.sumOf { it.score } / games.size
                for (g in games) {
                    total.add(g.score)
                    for (room in g.rooms.distinct()) byRoom.getOrPut(room) { Tally() }.add(g.score)
                }
            }
            val mean = pairScores.average()
            val variance = if (pairs < 2) 0.0 else pairScores.sumOf { (it - mean) * (it - mean) } / (pairs - 1)
            return DuelResult(total.score, 1.96 * sqrt(variance / pairs), total.games, byRoom)
        } finally {
            pool.shutdown()
        }
    }
}

/** Mesure le temps de chaque décision d'une IA (un seul fil, pour ne pas fausser la mesure). */
class TimedAi(private val ai: BattleAi) : BattleAi {
    private val nanos = ArrayList<Long>()

    override val handlesMoves: Boolean get() = ai.handlesMoves

    override fun chooseRushes(view: PlayerView, random: Random): Int? = ai.chooseRushes(view, random)

    override fun plan(view: PlayerView, random: Random): TurnPlan {
        val start = System.nanoTime()
        val plan = ai.plan(view, random)
        nanos += System.nanoTime() - start
        return plan
    }

    fun reset() = nanos.clear()

    /** Temps en millisecondes : moyenne, 95e centile, maximum. */
    fun summary(): Triple<Double, Double, Double> {
        val sorted = nanos.sorted()
        return Triple(sorted.average() / 1e6, sorted[(sorted.size - 1) * 95 / 100] / 1e6, sorted.last() / 1e6)
    }
}
