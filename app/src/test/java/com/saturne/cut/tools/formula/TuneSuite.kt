package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.ai.RandomAi
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** Un réglage candidat de la formule (outil d'analyse, hors moteur). */
data class Candidate(
    val efficiency: Double,
    val cost5: Double,
    val cost1: Double,
    val actors: Double,
    val highCostPersons: Double,
    /** Coût maximal des personnes dans les decks (null = pas de limite). */
    val personCap: Int?,
    /** Valeur du coût 2 et 4 (réglage fin, 1.0 = bible). */
    val cost4: Double = 1.0,
    val cost2: Double = 1.0,
) {
    fun params(): FormulaParams = FormulaParams(
        efficiency = efficiency,
        valueScale = doubleArrayOf(1.0, cost1, cost2, 1.0, cost4, cost5),
        actorScale = actors,
        personHighCostScale = highCostPersons,
    )

    val label: String
        get() = "eff $efficiency | c5 x$cost5 | c1 x$cost1 | acteurs x$actors | pers.4-5 x$highCostPersons | cap ${personCap ?: "-"}" +
            (if (cost4 != 1.0) " | c4 x$cost4" else "") + (if (cost2 != 1.0) " | c2 x$cost2" else "")
}

/** Indicateurs d'un candidat (en points de pourcentage ou en parts). */
class Score(val c: Candidate, val games: Int) {
    val winU = DoubleArray(6); val winN = DoubleArray(6)
    var flopU = 0.0; var flopN = 0.0; var flop1U = 0.0; var flop1N = 0.0
    var actU = 0.0; var dirU = 0.0; var actN = 0.0; var dirN = 0.0
    var skill = 0.0; var campA = 0.0
    var leader5U = 0.0; var leader5N = 0.0
    var tieRoomU = 0.0; var tieRoomN = 0.0
    var drawsU = 0.0; var drawsN = 0.0
    var lostN = 0.0; var lostU = 0.0
    var dirShareU = 0.0; var dirShareN = 0.0
    var p4vs6U = 0.0
    var energyN = 0.0
    var placedRate = DoubleArray(6)
    var persHigh = 0.0; var persLow = 0.0
    var overflow = 0L

    fun spread(w: DoubleArray) = (1..5).maxOf { w[it] } - (1..5).minOf { w[it] }

    /** Pénalité composite (0 = tous les objectifs tenus). */
    val penalty: Double
        get() = maxOf(0.0, spread(winU) - 3.0) * 2 +
            maxOf(0.0, flopN - 40.0) * 0.7 + maxOf(0.0, flop1N - 50.0) * 0.7 +
            maxOf(0.0, kotlin.math.abs(actU - dirU) - 1.0) * 1.5 +
            maxOf(0.0, 70.0 - skill) * 1.0 + kotlin.math.abs(campA - 50.0) * 2 +
            maxOf(0.0, 70.0 - leader5N) * 0.5 + maxOf(0.0, leader5N - 85.0) * 0.5 +
            tieRoomN * 0.15 + tieRoomU * 0.05

    companion object {
        fun tsvHeader() = listOf(
            "label", "pen", "spreadU", "winU1", "winU2", "winU3", "winU4", "winU5", "spreadN", "winN1", "winN2", "winN3", "winN4", "winN5",
            "flopU", "flopN", "flop1U", "flop1N", "actU", "dirU", "actN", "dirN", "skill", "campA", "lead5U", "lead5N",
            "tieU", "tieN", "drawU", "drawN", "lostN", "dirShareU", "dirShareN", "4v6U", "energyN", "persLow", "persHigh", "overflow",
        ).joinToString("\t")
    }

    fun tsv(): String {
        fun f(x: Double) = String.format(Locale.ROOT, "%.2f", x)
        val cells = listOf(c.label, f(penalty), f(spread(winU))) + (1..5).map { f(winU[it]) } + listOf(f(spread(winN))) + (1..5).map { f(winN[it]) } +
            listOf(flopU, flopN, flop1U, flop1N, actU, dirU, actN, dirN, skill, campA, leader5U, leader5N, tieRoomU, tieRoomN, drawsU, drawsN, lostN, dirShareU, dirShareN, p4vs6U, energyN, persLow, persHigh).map { f(it) } +
            listOf(overflow.toString())
        return cells.joinToString("\t")
    }
}

object TuneSuite {
    private fun pct(x: Double) = x * 100

    private fun kindRate(r: ScenarioResult, k: Int): Double {
        val pc = r.personCostKind
        return pct((1..5).sumOf { pc.winsInDeck[k * 8 + it] } / (1..5).sumOf { pc.inDeck[k * 8 + it] })
    }

    private fun grp(r: ScenarioResult, costs: IntRange): Double {
        val pc = r.personCostKind
        var w = 0.0; var n = 0L
        for (k in 0..1) for (c in costs) { w += pc.winsInDeck[k * 8 + c]; n += pc.inDeck[k * 8 + c] }
        return pct(w / n)
    }

    private fun leader5(r: ScenarioResult) = pct(r.leaderMatch[5] / r.leaderDecided[5].toDouble())

    fun seeds(blocks: Int): LongArray = LongArray(blocks) { 11_000L + it * 7_654_321L }

    /** Mesure complète d'un candidat. [perBlock] parties par bloc (x2 en miroir), [blocks] graines. */
    fun measure(raws: List<RawCard>, c: Candidate, perBlock: Int, blocks: Int): Score {
        val cat = Catalog(raws, c.params())
        val sd = seeds(blocks)
        val uni = Suite.uniform.copy(maxPersonCost = c.personCap)
        val nat = Suite.palier3.copy(maxPersonCost = c.personCap)
        fun run(name: String, ds: DeckSpec, ai2: com.saturne.cut.domain.battle.ai.BattleAi) =
            ScenarioRunner.run(ScenarioSpec(name, cat, DeckFactory(cat, ds), DeckFactory(cat, ds), Suite.greedy, ai2, perBlock, sd))
        val u = run("U", uni, Suite.greedy)
        val n = run("N", nat, Suite.greedy)
        val s = run("S", nat, RandomAi)
        val sc = Score(c, u.games + n.games + s.games)
        for (k in 1..5) { sc.winU[k] = pct(u.costFilm.winRateInDeck(k)); sc.winN[k] = pct(n.costFilm.winRateInDeck(k)) }
        sc.flopU = pct(u.costFilm.flops.sum().toDouble() / u.costFilm.placed.sum())
        sc.flopN = pct(n.costFilm.flops.sum().toDouble() / n.costFilm.placed.sum())
        sc.flop1U = pct(u.costFilm.flopRate(1)); sc.flop1N = pct(n.costFilm.flopRate(1))
        sc.actU = kindRate(u, 0); sc.dirU = kindRate(u, 1); sc.actN = kindRate(n, 0); sc.dirN = kindRate(n, 1)
        sc.skill = pct((s.c1Wins + 0.5 * s.draws) / s.games)
        sc.campA = pct(u.campA / (u.campA + u.campB).toDouble())
        sc.leader5U = leader5(u); sc.leader5N = leader5(n)
        sc.tieRoomU = pct(u.roomsTied.toDouble() / u.roomsTotal); sc.tieRoomN = pct(n.roomsTied.toDouble() / n.roomsTotal)
        sc.drawsU = pct(u.draws.toDouble() / u.games); sc.drawsN = pct(n.draws.toDouble() / n.games)
        sc.lostN = pct(n.dmgLost.toDouble() / (n.dmgApplied + n.dmgLost))
        sc.lostU = pct(u.dmgLost.toDouble() / (u.dmgApplied + u.dmgLost))
        sc.dirShareU = pct(u.captureDirectorPv.toDouble() / u.capturePv); sc.dirShareN = pct(n.captureDirectorPv.toDouble() / n.capturePv)
        sc.p4vs6U = pct(u.byPersons[4] / u.byPersonsN[4].coerceAtLeast(1))
        sc.energyN = pct(n.energySpent.toDouble() / n.energyAvail)
        sc.persLow = grp(u, 1..2); sc.persHigh = grp(u, 4..5)
        sc.overflow = u.cardOverflow + n.cardOverflow
        for (k in 1..5) sc.placedRate[k] = n.costFilm.placed[k] / n.costFilm.inDeck[k].toDouble()
        return sc
    }

    /** Recherche en grille parallèle ; écrit un TSV trié par pénalité. */
    fun grid(raws: List<RawCard>, perBlock: Int, blocks: Int, cands: List<Candidate>, out: File) {
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        val futures: List<Future<Score>> = cands.map { c -> pool.submit<Score> { measure(raws, c, perBlock, blocks) } }
        val scores = futures.map { it.get() }
        pool.shutdown()
        out.writeText(Score.tsvHeader() + "\n" + scores.sortedBy { it.penalty }.joinToString("\n") { it.tsv() } + "\n")
    }

    fun fullGrid(): List<Candidate> {
        val out = ArrayList<Candidate>()
        for (eff in listOf(0.7, 0.8, 0.9))
            for (c5 in listOf(1.0, 0.9, 0.85, 0.8))
                for (c1 in listOf(1.0, 1.1, 1.15, 1.2, 1.25))
                    for (act in listOf(1.0, 1.5, 2.0))
                        for (hi in listOf(1.0, 1.5))
                            for (cap in listOf<Int?>(null, 3))
                                out += Candidate(eff, c5, c1, act, hi, cap)
        return out
    }

    fun fineGrid(): List<Candidate> {
        val out = ArrayList<Candidate>()
        for (eff in listOf(0.8, 0.85, 0.9))
            for (c5 in listOf(0.8, 0.85, 0.9))
                for (c1 in listOf(1.15, 1.2, 1.25, 1.3))
                    for (act in listOf(1.5, 2.0))
                        for (hi in listOf(1.0, 1.5))
                            out += Candidate(eff, c5, c1, act, hi, null)
        return out
    }

    val finalists: List<Pair<String, Candidate>> = listOf(
        "avant" to Candidate(0.6, 1.0, 1.0, 1.0, 1.0, null),
        "reco" to Candidate(0.9, 0.9, 1.25, 1.5, 1.0, null),
        "altA" to Candidate(0.9, 0.85, 1.3, 1.5, 1.0, null),
        "altB" to Candidate(0.8, 0.85, 1.3, 1.5, 1.0, null),
    )

    /** Vérification complète des finalistes : indicateurs, decks mono-coût, carte par carte. Fichiers par finaliste. */
    fun finalReport(raws: List<RawCard>, perBlock: Int): String {
        val dir = Suite.reportsDir()
        val pool = Executors.newFixedThreadPool(4)
        val jobs = finalists.map { (name, c) ->
            pool.submit<String> {
                val sc = measure(raws, c, perBlock, 4)
                val cat = Catalog(raws, c.params())
                val arch = Suite.archetypes(cat, perBlock / 3)
                val card = Suite.perCard(cat, perBlock * 2)
                val f = { x: Double -> String.format(Locale.ROOT, "%.1f", x) }
                val head = "# $name : ${c.label}\n\nparties par scénario : ${sc.games / 3}\n\n" +
                    "placement films posés/dans deck (naturel) coûts 1-5 : " + (1..5).joinToString(" / ") { f(sc.placedRate[it] * 100) } + "\n\n" +
                    Score.tsvHeader().replace("\t", " | ") + "\n" + sc.tsv().replace("\t", " | ") + "\n\n"
                File(dir, "cineclap-final-$name.md").writeText(head + arch + "\n" + card)
                name
            }
        }
        jobs.forEach { it.get() }
        pool.shutdown()
        return "ok"
    }

    fun run(raws: List<RawCard>, mode: String, perBlock: Int): String {
        val dir = Suite.reportsDir()
        when {
            mode == "grid" -> grid(raws, perBlock, 2, fullGrid(), File(dir, "cineclap-tune-grid.tsv"))
            mode == "fine" -> grid(raws, perBlock, 4, fineGrid(), File(dir, "cineclap-tune-fine.tsv"))
            mode == "final" -> finalReport(raws, perBlock)
            else -> error("mode inconnu $mode")
        }
        return "ok"
    }
}
