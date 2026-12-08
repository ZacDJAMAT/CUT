package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.CaptureResolver
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.AuraComputed
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.PersonDef
import com.saturne.cut.domain.battle.model.RoomCaptured
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnStarted
import kotlin.random.Random

/** Accumulateurs par case (coût, profil, carte...) ; une case = une ligne de rapport. */
class Acc(val size: Int) {
    val inDeck = LongArray(size)
    val winsInDeck = DoubleArray(size)
    val placed = LongArray(size)
    val winsPlaced = DoubleArray(size)
    val flops = LongArray(size)
    val atkEngaged = LongArray(size)
    val cardTurns = LongArray(size)
    val pvEnd = LongArray(size)
    val survivors = LongArray(size)
    val nomAtk = LongArray(size)
    val nomPv = LongArray(size)
    val energyPlaced = LongArray(size)
    val nomValue = DoubleArray(size)

    fun winRateInDeck(i: Int) = if (inDeck[i] == 0L) Double.NaN else winsInDeck[i] / inDeck[i]
    fun winRatePlaced(i: Int) = if (placed[i] == 0L) Double.NaN else winsPlaced[i] / placed[i]
    fun winRateNotPlayed(i: Int): Double {
        val n = inDeck[i] - placed[i]
        return if (n <= 0) Double.NaN else (winsInDeck[i] - winsPlaced[i]) / n
    }
    fun flopRate(i: Int) = if (placed[i] == 0L) Double.NaN else flops[i].toDouble() / placed[i]
    fun atkPerTurn(i: Int) = if (cardTurns[i] == 0L) Double.NaN else atkEngaged[i].toDouble() / cardTurns[i]
    fun pvEndPerSurvivor(i: Int) = if (survivors[i] == 0L) Double.NaN else pvEnd[i].toDouble() / survivors[i]
}

class Regression(val xs: ArrayList<DoubleArray> = ArrayList(), val ys: ArrayList<Double> = ArrayList())

/** Résultat agrégé d'un scénario. */
class ScenarioResult(val name: String, val catalog: Catalog) {
    var games = 0
    var c1Wins = 0; var c2Wins = 0; var draws = 0
    var campA = 0; var campB = 0
    val blockC1 = ArrayList<Double>()
    var roomsTotal = 0L; var roomsTied = 0L; var gamesWithTiedRoom = 0L
    var capturePv = 0L; var captureDirectorPv = 0L
    var dmgApplied = 0L; var dmgLost = 0L
    var energySpent = 0L; var energyAvail = 0L
    val leaderMatch = LongArray(7); val leaderDecided = LongArray(7); val leaderTied = LongArray(7)
    var seatsFilled = 0L; var seatsFlopped = 0L; var fullSides = 0L; var sidesTotal = 0L
    var cardOverflow = 0L; var gamesWithFlop = 0L; var firstFlopTurnSum = 0L
    var marginPvSum = 0.0; var closeGames = 0L
    var filmsPlacedTotal = 0L; var personsPlacedTotal = 0L
    var roomsDiffSum = 0L
    var tieBrokenByPv = 0L
    val costFilm = Acc(8); val profile = Acc(4); val costProfile = Acc(8 * 4); val rarityF = Acc(6)
    val costU = Acc(8 * 3); val card = Acc(catalog.raws.size)
    val personCostKind = Acc(2 * 8); val personRarity = Acc(6)
    /** Victoire par nombre de réalisateurs / de personnes dans le deck. */
    val byDirectors = DoubleArray(8); val byDirectorsN = LongArray(8)
    val byPersons = DoubleArray(8); val byPersonsN = LongArray(8)
    /** Index personnes * 8 + réalisateurs. */
    val byPD = DoubleArray(64); val byPDN = LongArray(64)
    val deckRegression = Regression()
    val placedRegression = Regression()
}

/** Collecte à partir du flux d'événements d'une partie (instances 0..11 camp A, 12..23 camp B). */
class Collector(private val cat: Catalog, private val res: ScenarioResult, private val combatStart: Int) : EventSink {
    private val idx = IntArray(24)
    private val placed = BooleanArray(24)
    private val flopped = BooleanArray(24)
    private val remaining = IntArray(24)
    private val atkSum = IntArray(24)
    private val turns = IntArray(24)
    private var turn = 0
    private var flopThisGame = false
    private var tiedRoom = false
    var spentA = 0; var spentB = 0

    fun begin(a: List<CardDef>, b: List<CardDef>) {
        placed.fill(false); flopped.fill(false); remaining.fill(0); atkSum.fill(0); turns.fill(0)
        turn = 0; flopThisGame = false; tiedRoom = false; spentA = 0; spentB = 0
        a.forEachIndexed { i, d -> idx[i] = cat.indexOf(d) }
        b.forEachIndexed { i, d -> idx[CardInstance.SIDE_B_OFFSET + i] = cat.indexOf(d) }
    }

    override fun emit(event: BattleEvent) {
        when (event) {
            is TurnStarted -> turn = event.turn
            is CardPlaced -> {
                placed[event.instanceId] = true
                val c = cat.metas[idx[event.instanceId]].cost
                if (event.side == Side.A) spentA += c else spentB += c
            }
            is AuraComputed -> {
                val i = event.instanceId
                remaining[i] = event.maxPv - event.damage
                if (event.atk > CAP || event.maxPv > CAP) res.cardOverflow++
                if (turn >= combatStart) { atkSum[i] += event.atk; turns[i]++ }
            }
            is DamageDealt -> {
                remaining[event.targetInstanceId] -= event.amount
                res.dmgApplied += event.amount; res.dmgLost += event.lost
            }
            is CardFlopped -> {
                flopped[event.instanceId] = true; remaining[event.instanceId] = 0
                if (!flopThisGame) { flopThisGame = true; res.gamesWithFlop++; res.firstFlopTurnSum += turn }
            }
            is RoomCaptured -> {
                res.roomsTotal++
                if (event.winner == null) { res.roomsTied++; tiedRoom = true }
                res.capturePv += event.pvA + event.pvB
                res.captureDirectorPv += event.bonusPvA + event.bonusPvB
            }
            else -> Unit
        }
    }

    /** [scoreA] : 1 victoire de A, 0,5 égalité, 0 défaite. */
    fun end(scoreA: Double) {
        if (tiedRoom) res.gamesWithTiedRoom++
        var persA = 0; var dirA = 0; var persB = 0; var dirB = 0
        for (slot in 0 until 24) {
            val m = cat.metas[idx[slot]]
            val w = if (slot < CardInstance.SIDE_B_OFFSET) scoreA else 1 - scoreA
            val p = placed[slot]
            val survived = p && !flopped[slot]
            if (m.isFilm) {
                add(res.costFilm, m.cost, m, w, slot, survived)
                add(res.profile, m.profile, m, w, slot, survived)
                add(res.costProfile, m.cost * 4 + m.profile, m, w, slot, survived)
                add(res.rarityF, m.rarity, m, w, slot, survived)
                add(res.costU, m.cost * 3 + m.uTercile, m, w, slot, survived)
                add(res.card, idx[slot], m, w, slot, survived)
            } else {
                val dir = slot2IsDirector(slot)
                val kind = if (dir) 1 else 0
                addPerson(res.personCostKind, kind * 8 + m.cost, w, p)
                addPerson(res.personRarity, m.rarity, w, p)
                addPerson(res.card, idx[slot], w, p)
                if (slot < CardInstance.SIDE_B_OFFSET) { persA++; if (dir) dirA++ } else { persB++; if (dir) dirB++ }
            }
        }
        res.byDirectors[dirA] += scoreA; res.byDirectorsN[dirA]++
        res.byDirectors[dirB] += 1 - scoreA; res.byDirectorsN[dirB]++
        res.byPD[persA * 8 + dirA] += scoreA; res.byPDN[persA * 8 + dirA]++
        res.byPD[persB * 8 + dirB] += 1 - scoreA; res.byPDN[persB * 8 + dirB]++
        res.byPersons[persA] += scoreA; res.byPersonsN[persA]++
        res.byPersons[persB] += 1 - scoreA; res.byPersonsN[persB]++
    }

    /** Une personne du deck est un réalisateur si son id commence par « d » (voir [Catalog]). */
    var defs: Array<CardDef?> = arrayOfNulls(24)
    private fun slot2IsDirector(slot: Int) = defs[slot]?.id?.startsWith("d") == true

    private fun add(a: Acc, bin: Int, m: CardMeta, w: Double, slot: Int, survived: Boolean) {
        a.inDeck[bin]++; a.winsInDeck[bin] += w
        if (!placed[slot]) return
        a.placed[bin]++; a.winsPlaced[bin] += w
        a.energyPlaced[bin] += m.cost.toLong()
        a.nomAtk[bin] += m.atk.toLong(); a.nomPv[bin] += m.pv.toLong()
        a.nomValue[bin] += m.pv + cat.params.efficiency * cat.params.combatsByCost[m.cost] * m.atk
        a.atkEngaged[bin] += atkSum[slot].toLong(); a.cardTurns[bin] += turns[slot].toLong()
        if (flopped[slot]) a.flops[bin]++
        if (survived) { a.pvEnd[bin] += remaining[slot].toLong(); a.survivors[bin]++ }
    }

    private fun addPerson(a: Acc, bin: Int, w: Double, p: Boolean) {
        a.inDeck[bin]++; a.winsInDeck[bin] += w
        if (p) { a.placed[bin]++; a.winsPlaced[bin] += w }
    }

    companion object { const val CAP = 99 }
}

class ScenarioSpec(
    val name: String, val catalog: Catalog,
    val deck1: DeckFactory, val deck2: DeckFactory,
    val ai1: BattleAi, val ai2: BattleAi,
    val gamesPerBlock: Int, val baseSeeds: LongArray,
    val config: BattleConfig = BattleConfig(),
    val withRegression: Boolean = false,
)

object ScenarioRunner {
    /** Chaque bloc = une graine de base ; chaque tirage de decks est joué dans les deux camps (miroir). */
    fun run(spec: ScenarioSpec): ScenarioResult {
        val res = ScenarioResult(spec.name, spec.catalog)
        val col = Collector(spec.catalog, res, spec.config.combatStartTurn)
        for (base in spec.baseSeeds) {
            var c1Block = 0.0; var nBlock = 0
            for (g in 0 until spec.gamesPerBlock) {
                val seed = base + g
                val rng = Random(seed * 7919L + 13)
                val d1 = spec.deck1.generate(rng)
                val d2 = spec.deck2.generate(rng)
                for (mirrored in 0..1) {
                    val c1IsA = mirrored == 0
                    val da = if (c1IsA) d1 else d2
                    val db = if (c1IsA) d2 else d1
                    val aa = if (c1IsA) spec.ai1 else spec.ai2
                    val ab = if (c1IsA) spec.ai2 else spec.ai1
                    val scoreA = play(spec, res, col, da, db, aa, ab, seed)
                    val c1Score = if (c1IsA) scoreA else 1 - scoreA
                    res.games++
                    when {
                        c1Score == 1.0 -> res.c1Wins++
                        c1Score == 0.0 -> res.c2Wins++
                        else -> res.draws++
                    }
                    if (scoreA == 1.0) res.campA++ else if (scoreA == 0.0) res.campB++
                    c1Block += c1Score; nBlock++
                    if (spec.withRegression) regress(spec, res, da, db, scoreA)
                }
            }
            res.blockC1 += c1Block / nBlock
        }
        return res
    }

    private fun regress(spec: ScenarioSpec, res: ScenarioResult, da: List<CardDef>, db: List<CardDef>, scoreA: Double) {
        val x = DoubleArray(DECK_FEATURES)
        fun feat(deck: List<CardDef>, sign: Double) {
            for (d in deck) {
                when (d) {
                    is FilmDef -> if (d.cost in 2..5) x[d.cost - 2] += sign
                    is PersonDef -> if (d.kind.name == "ACTOR") x[4] += sign else x[5] += sign
                }
            }
        }
        feat(da, 1.0); feat(db, -1.0)
        res.deckRegression.xs += x
        res.deckRegression.ys += (scoreA - 0.5) * 2
    }

    private fun play(
        spec: ScenarioSpec, res: ScenarioResult, col: Collector,
        da: List<CardDef>, db: List<CardDef>, aa: BattleAi, ab: BattleAi, seed: Long,
    ): Double {
        val config = spec.config
        col.begin(da, db)
        for (i in 0 until 12) { col.defs[i] = da.getOrNull(i); col.defs[12 + i] = db.getOrNull(i) }
        val ra = Random(seed * 31 + 1)
        val rb = Random(seed * 31 + 2)
        var state = BattleEngine.newGame(da, db, config, Random(seed), col)
        val leaders = arrayOfNulls<GameOutcome>(config.turns + 1)
        repeat(config.turns) {
            state = BattleEngine.beginTurn(state, config, col)
            val pa = aa.plan(PlayerView.of(state, Side.A, config), ra)
            val pb = ab.plan(PlayerView.of(state, Side.B, config), rb)
            state = when (val r = BattleEngine.resolveTurn(state, pa, pb, config, col)) {
                is TurnResolution.Resolved -> r.state
                is TurnResolution.Rejected -> error("plan illégal ${r.side} : ${r.error}")
            }
            if (state.turn >= config.combatStartTurn) leaders[state.turn] = CaptureResolver.outcome(CaptureResolver.capture(state, config))
        }
        val outcome = state.outcome ?: error("pas de résultat")
        val scoreA = when (outcome) { is GameOutcome.Win -> if (outcome.winner == Side.A) 1.0 else 0.0; is GameOutcome.Draw -> 0.5 }
        col.end(scoreA)
        // énergie
        res.energySpent += col.spentA + col.spentB
        res.energyAvail += 2L * (1..config.turns).sumOf { config.energyAt(it) }
        // leader par tour
        for (t in config.combatStartTurn..config.turns) {
            val l = leaders[t] ?: continue
            if (scoreA == 0.5) continue
            res.leaderDecided[t]++
            when (l) {
                is GameOutcome.Draw -> res.leaderTied[t]++
                is GameOutcome.Win -> if ((l.winner == Side.A) == (scoreA == 1.0)) res.leaderMatch[t]++
            }
        }
        // occupation des sièges, égalités de salles, marge
        for (room in state.rooms) for (side in Side.entries) {
            val seats = room.seats(side)
            res.sidesTotal++
            if (seats.size >= config.seatsPerSide) res.fullSides++
            for (s in seats) { res.seatsFilled++; if (s.flopped) res.seatsFlopped++ }
        }
        val caps = outcome.captures
        res.roomsDiffSum += kotlin.math.abs(caps.count(Side.A) - caps.count(Side.B))
        val total = (caps.totalPvA + caps.totalPvB).coerceAtLeast(1)
        res.marginPvSum += kotlin.math.abs(caps.totalPvA - caps.totalPvB).toDouble() / total
        return scoreA
    }

    const val DECK_FEATURES = 6
}
