package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.sim.GameRunner
import com.saturne.cut.domain.model.CardKind
import java.util.concurrent.Executors
import kotlin.random.Random

/**
 * Une confrontation : le concurrent 1 (style [style1], IA [ai1]) contre le concurrent 2, sur [pairs] paires de decks.
 * Chaque paire est jouée [seedsPerPair] fois dans chaque camp (mélanges différents), ce qui donne son taux de victoire propre.
 */
class Matchup(
    val name: String,
    val templates: TemplateSource,
    val style1: DeckStyle,
    val style2: DeckStyle,
    val ai1: BattleAi,
    val ai2: BattleAi,
    val pairs: Int,
    val seedsPerPair: Int,
    val baseSeed: Long = 1L,
    val config: BattleConfig = BattleConfig(),
    /** Gabarits des concurrents à partir du gabarit tiré (par défaut le même pour les deux). */
    val template1: (DeckTemplate, Random) -> DeckTemplate = { t, _ -> t },
    val template2: (DeckTemplate, Random) -> DeckTemplate = { t, _ -> t },
)

/** Compteurs par catégorie de carte (coût x profil, etc.) : présence dans un deck, victoires, poses et flops. */
class CategoryStats(val size: Int) {
    val inDeck = LongArray(size)
    val wins = DoubleArray(size)
    val placed = LongArray(size)
    val flops = LongArray(size)

    fun add(bin: Int, score: Double, wasPlaced: Boolean, flopped: Boolean) {
        inDeck[bin]++
        wins[bin] += score
        if (wasPlaced) placed[bin]++
        if (flopped) flops[bin]++
    }

    fun merge(o: CategoryStats) {
        for (i in 0 until size) {
            inDeck[i] += o.inDeck[i]; wins[i] += o.wins[i]; placed[i] += o.placed[i]; flops[i] += o.flops[i]
        }
    }

    fun winRate(bin: Int) = if (inDeck[bin] == 0L) Double.NaN else wins[bin] / inDeck[bin]
    fun placeRate(bin: Int) = if (inDeck[bin] == 0L) Double.NaN else placed[bin].toDouble() / inDeck[bin]
    fun flopRate(bin: Int) = if (placed[bin] == 0L) Double.NaN else flops[bin].toDouble() / placed[bin]
}

/** Résultat agrégé d'une confrontation. */
class MatchupResult(val matchup: Matchup) {
    /** Taux de victoire du concurrent 1 dans chaque paire (égalité = 1/2). */
    val pairRates = ArrayList<Double>()
    var games = 0L
    var score1 = 0.0
    var draws = 0L
    var roomsTotal = 0L
    var roomsTied = 0L
    var fallbacks = 0L
    var elapsedMs = 0L

    /** Films : coût x profil (tank, équilibré, canon). */
    val filmShape = CategoryStats(BINS_COST_X3)
    /** Films : coût x tiers de bande (bas, milieu, haut). */
    val filmBand = CategoryStats(BINS_COST_X3)
    /** Personnes : type (0 acteur, 1 réalisateur) x coût. */
    val personKind = CategoryStats(2 * COST_BINS)
    /** Personnes : tiers de bande. */
    val personBand = CategoryStats(3)

    val winRate1: Double get() = score1 / games

    internal fun merge(o: MatchupResult) {
        pairRates += o.pairRates
        games += o.games; score1 += o.score1; draws += o.draws
        roomsTotal += o.roomsTotal; roomsTied += o.roomsTied; fallbacks += o.fallbacks
        filmShape.merge(o.filmShape); filmBand.merge(o.filmBand); personKind.merge(o.personKind); personBand.merge(o.personBand)
    }

    companion object {
        const val COST_BINS = 6
        const val BINS_COST_X3 = COST_BINS * 3
    }
}

/** Exécution parallèle et déterministe des confrontations (une tâche par paire, fusion dans l'ordre des paires). */
class BalanceRunner(private val pool: BalancePool, threads: Int = Runtime.getRuntime().availableProcessors()) : AutoCloseable {
    private val filler = DeckFiller(pool)
    private val executor = Executors.newFixedThreadPool(threads.coerceAtLeast(1))

    fun run(m: Matchup): MatchupResult {
        val started = System.nanoTime()
        val futures = (0 until m.pairs).map { p -> executor.submit<MatchupResult> { playPair(m, p) } }
        val total = MatchupResult(m)
        for (f in futures) total.merge(f.get())
        total.elapsedMs = (System.nanoTime() - started) / 1_000_000
        return total
    }

    override fun close() {
        executor.shutdown()
    }

    private fun playPair(m: Matchup, pair: Int): MatchupResult {
        val res = MatchupResult(m)
        val rng = Random(m.baseSeed * 1_000_003L + pair)
        val drawn = m.templates.draw(pool, rng)
        val t1 = m.template1(drawn, rng)
        val t2 = m.template2(drawn, rng)
        val f1 = filler.fill(t1, m.style1, rng)
        val f2 = filler.fill(t2, m.style2, rng)
        res.fallbacks += f1.fallbacks + f2.fallbacks
        var pairScore = 0.0
        var pairGames = 0
        for (s in 0 until m.seedsPerPair) {
            val seed = m.baseSeed * 7_919L + pair * 1_000L + s
            for (c1IsA in booleanArrayOf(true, false)) {
                val da = if (c1IsA) f1.deck else f2.deck
                val db = if (c1IsA) f2.deck else f1.deck
                val end = GameRunner.play(da, db, if (c1IsA) m.ai1 else m.ai2, if (c1IsA) m.ai2 else m.ai1, m.config, seed)
                val outcome = end.outcome ?: error("partie sans résultat (graine $seed)")
                val scoreA = when (outcome) {
                    is GameOutcome.Win -> if (outcome.winner == Side.A) 1.0 else 0.0
                    is GameOutcome.Draw -> 0.5
                }
                val score1 = if (c1IsA) scoreA else 1 - scoreA
                res.games++; res.score1 += score1
                if (outcome is GameOutcome.Draw) res.draws++
                res.roomsTotal += outcome.captures.byRoom.size
                res.roomsTied += outcome.captures.byRoom.count { it == null }
                collectCards(res, end, da, db, scoreA)
                pairScore += score1; pairGames++
            }
        }
        res.pairRates += pairScore / pairGames
        return res
    }

    /** Attribue à chaque carte des deux decks le score de son camp, et note si elle a été posée et si elle a flop. */
    private fun collectCards(res: MatchupResult, end: BattleState, da: List<CardDef>, db: List<CardDef>, scoreA: Double) {
        val placed = BooleanArray(2 * CardInstance.SIDE_B_OFFSET)
        val flopped = BooleanArray(2 * CardInstance.SIDE_B_OFFSET)
        for (room in end.rooms) for (side in Side.entries) for (seat in room.seats(side)) {
            placed[seat.card.instanceId] = true
            if (seat.flopped) flopped[seat.card.instanceId] = true
        }
        for ((offset, deck, score) in listOf(Triple(0, da, scoreA), Triple(CardInstance.SIDE_B_OFFSET, db, 1 - scoreA))) {
            deck.forEachIndexed { i, def ->
                val card = pool.cards[pool.indexOf(def.id)]
                val p = placed[offset + i]
                val f = flopped[offset + i]
                if (def is PersonDef) {
                    val kind = if (def.kind == CardKind.ACTOR) 0 else 1
                    res.personKind.add(kind * MatchupResult.COST_BINS + card.cost, score, p, false)
                    res.personBand.add(card.bandTercile, score, p, false)
                } else {
                    res.filmShape.add(card.cost * 3 + card.shape.ordinal, score, p, f)
                    res.filmBand.add(card.cost * 3 + card.bandTercile, score, p, f)
                }
            }
        }
    }
}
