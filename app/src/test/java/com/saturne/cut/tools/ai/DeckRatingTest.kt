package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.deck.DeckGenerator
import com.saturne.cut.domain.deck.DeckRating
import com.saturne.cut.domain.deck.DeckRecipe
import com.saturne.cut.domain.deck.DeckRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlin.math.abs
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Ajustement de la note de deck (plan-ia-boss.md, lot 1), désactivé par défaut : `CINECLAP_DECK_RATING=1`
 * (CINECLAP_DECKS : decks d'entraînement, 1 200 ; CINECLAP_PANEL : decks du panel, 40).
 * Force d'un deck = son score contre le panel, même IA stratège des deux côtés, en Elo. Écrit
 * `app/build/reports/cineclap-deck-rating.md` avec les poids à reporter dans `DeckRating`.
 */
class DeckRatingTest {
    private val ai = StrategistAi(StrategistAiConfig(opponentSamples = 0))
    private val config = RealBattleConfig.WITH_ROOMS

    private fun randomRecipe(r: Random) = DeckRecipe(
        costDrop = r.nextInt(0, 3), dropChance = r.nextDouble(),
        ranks = r.nextDouble(0.0, 0.8).let { lo -> lo..(lo + r.nextDouble(0.2, 1.0 - lo + 0.2)).coerceAtMost(1.0) },
        castingLinks = r.nextInt(0, 4), saga = r.nextBoolean(), mythicChance = r.nextDouble(),
    )

    /** Un deck visé reste dans la structure imposée aux joueurs, sur 10 000 graines, et la cible est approchée. */
    @Test fun nearDecksAreValidOn10000Seeds() {
        val decks = AiBenchDecks.load()
        val gaps = ArrayList<Double>()
        repeat(10_000) { seed ->
            val target = -150.0 + (seed % 7) * 50.0
            val deck = DeckGenerator.generateNear(decks.pool, target, 15.0, Random(seed), allowMythic = true)
            assertTrue("graine $seed : $deck", DeckRules.layout(deck).isComplete)
            assertEquals(12, deck.map { it.id }.toSet().size)
            if (seed % 7 in 1..5) gaps += abs(DeckRating.of(deck, decks.pool) - target)
        }
        val median = gaps.sorted()[gaps.size / 2]
        println("écart médian à la cible : $median")
        assertTrue("écart médian $median", median <= 15.0)
        assertEquals(
            DeckGenerator.generateNear(decks.pool, 0.0, 15.0, Random(3), allowMythic = true),
            DeckGenerator.generateNear(decks.pool, 0.0, 15.0, Random(3), allowMythic = true),
        )
    }

    /** Une mythique au plus par défaut ; avec une limite plus haute (deck cheaté), l'adversaire peut en avoir plusieurs, toujours dans la structure. */
    @Test fun severalMythicsOnlyWhenTheLimitAllows() {
        val decks = AiBenchDecks.load()
        var several = 0
        repeat(2_000) { seed ->
            val target = 0.0 + (seed % 5) * 50.0
            val one = DeckGenerator.generateNear(decks.pool, target, 15.0, Random(seed), allowMythic = true)
            assertTrue("graine $seed : ${one.count { it.isMythic }} mythiques", one.count { it.isMythic } <= 1)
            val many = DeckGenerator.generateNear(decks.pool, target, 15.0, Random(seed), allowMythic = true, maxMythics = 8)
            assertTrue("graine $seed : deck hors structure", DeckRules.layout(many).isComplete)
            if (many.count { it.isMythic } >= 2) several++
        }
        println("decks à plusieurs mythiques : $several sur 2000")
        assertTrue("jamais plusieurs mythiques", several > 0)
    }

    /** Un joueur sans mythique n'affronte jamais de mythique, à aucune note visée (régression constatée en jeu). */
    @Test fun noMythicAgainstADeckWithoutOne() {
        val decks = AiBenchDecks.load()
        var withMythic = 0
        val gaps = ArrayList<Double>()
        repeat(3_000) { seed ->
            val target = -100.0 + (seed % 5) * 50.0
            val deck = DeckGenerator.generateNear(decks.pool, target, 15.0, Random(seed), allowMythic = false)
            assertTrue("sans mythique, graine $seed", deck.none { it.isMythic })
            gaps += abs(DeckRating.of(deck, decks.pool) - target)
            if (DeckGenerator.generateNear(decks.pool, target, 15.0, Random(seed), allowMythic = true).any { it.isMythic }) withMythic++
        }
        val median = gaps.sorted()[gaps.size / 2]
        println("sans mythique : écart médian à la cible $median, 90e centile ${gaps.sorted()[gaps.size * 9 / 10]}")
        assertTrue("écart médian sans mythique : $median", median <= 20.0)
        // Le réglage autorisé peut en tirer : le test ne vérifie pas un faux positif
        assertTrue("aucune mythique même autorisée", withMythic > 0)
    }

    /** « La note prédit les victoires » : un deck mieux noté bat l'autre, et d'autant plus que l'écart est grand. */
    @Test fun ratingGapPredictsDirectResults() {
        val decks = AiBenchDecks.load()
        val pairs = 300
        val threads = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        class Result(val gap: Double, val score: Double)
        val results = try {
            (0 until pairs).map { p ->
                threads.submit<Result> {
                    val r = Random(31_000 + p)
                    val a = DeckGenerator.generateNear(decks.pool, r.nextDouble(-150.0, 100.0), 15.0, r, allowMythic = true)
                    val b = DeckGenerator.generateNear(decks.pool, r.nextDouble(-150.0, 100.0), 15.0, r, allowMythic = true)
                    val da = decks.battleOf(a.map { it.id })
                    val db = decks.battleOf(b.map { it.id })
                    var score = 0.0
                    for (k in 0 until 4) {
                        val seed = 700_000L + p * 10 + k
                        val swap = k % 2 == 1
                        val end = if (!swap) AiBench.play(da, db, ai, ai, config, seed) else AiBench.play(db, da, ai, ai, config, seed)
                        val mine = if (swap) Side.B else Side.A
                        score += when (val o = end.outcome) {
                            is GameOutcome.Win -> if (o.winner == mine) 1.0 else 0.0
                            else -> 0.5
                        }
                    }
                    Result(DeckRating.of(a, decks.pool) - DeckRating.of(b, decks.pool), score / 4)
                }
            }.map { it.get() }
        } finally {
            threads.shutdown()
        }
        val big = results.filter { abs(it.gap) >= 100 }
        val bigWins = big.sumOf { if (it.gap > 0) it.score else 1 - it.score } / big.size
        val small = results.filter { abs(it.gap) < 40 }
        val smallWins = small.sumOf { if (it.gap > 0) it.score else 1 - it.score } / small.size
        println("écart de note ≥ 100 : le mieux noté gagne ${"%.1f".format(bigWins * 100)} % (${big.size} paires) ; < 40 : ${"%.1f".format(smallWins * 100)} % (${small.size} paires)")
        assertTrue("écart ≥ 100 : $bigWins", bigWins > 0.6)
        assertTrue("écart < 40 : $smallWins", smallWins < bigWins)
    }

    @Test fun fit() {
        assumeTrue("désactivé (CINECLAP_DECK_RATING)", System.getenv("CINECLAP_DECK_RATING") == "1")
        val count = System.getenv("CINECLAP_DECKS")?.toInt() ?: 1_200
        val panelSize = System.getenv("CINECLAP_PANEL")?.toInt() ?: 40
        val decks = AiBenchDecks.load()
        val pool = decks.pool
        val rnd = Random(77)
        val panel = List(panelSize) { i ->
            val r = Random(900_000 + i)
            if (i % 2 == 0) decks.drawBattle(r) else decks.battleOf(DeckGenerator.generate(pool, DifficultyLevel.entries[i / 2 % 5].recipe, r).map { it.id })
        }
        // Decks d'entraînement : du hasard, des recettes des niveaux et des recettes tirées au sort, pour couvrir toutes les forces
        val trainIds: List<List<DeckCard>> = List(count) { i ->
            val r = Random(100_000 + i)
            when (i % 3) {
                0 -> drawIds(decks, r)
                1 -> DeckGenerator.generate(pool, DifficultyLevel.entries[(i / 3) % 5].recipe, r)
                else -> DeckGenerator.generate(pool, randomRecipe(r), r)
            }
        }
        val threads = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        val strength: DoubleArray
        try {
            strength = trainIds.mapIndexed { i, deck ->
                threads.submit<Double> {
                    val mine = decks.battleOf(deck.map { it.id })
                    var score = 0.0
                    var games = 0
                    for ((j, other) in panel.withIndex()) for (side in Side.entries) {
                        val seed = 500_000L + i * 100L + j
                        val end = if (side == Side.A) AiBench.play(mine, other, ai, ai, config, seed) else AiBench.play(other, mine, ai, ai, config, seed)
                        score += when (val o = end.outcome) {
                            is GameOutcome.Win -> if (o.winner == side) 1.0 else 0.0
                            else -> 0.5
                        }
                        games++
                    }
                    OracleBench.elo((score / games).coerceIn(0.5 / games, 1 - 0.5 / games))
                }
            }.map { it.get() }.toDoubleArray()
        } finally {
            threads.shutdown()
        }
        val x = trainIds.map { deck -> DeckRating.features(deck.map { pool.find(it.id)!! }) }
        val split = count * 4 / 5
        val w = ols(x.take(split), strength.take(split))
        fun predict(f: DoubleArray) = w[0] + f.indices.sumOf { w[it + 1] * f[it] }
        val test = (split until count)
        val pred = test.map { predict(x[it]) }
        val actual = test.map { strength[it] }
        val corr = correlation(pred, actual)
        val rmse = sqrt(pred.indices.sumOf { (pred[it] - actual[it]).let { d -> d * d } } / pred.size)
        val spread = sqrt(actual.sumOf { (it - actual.average()).let { d -> d * d } } / actual.size)
        val out = StringBuilder("# Note de deck (lot 1)\n\n$count decks, panel de $panelSize decks, 80 % pour l'ajustement, 20 % pour la mesure.\n\n")
        out.appendLine("- Force mesurée : moyenne ${f(strength.average())}, écart-type ${f(spread)} Elo (decks de test).")
        out.appendLine("- Sur les decks de test : corrélation ${String.format(Locale.ROOT, "%.3f", corr)}, erreur quadratique ${f(rmse)} Elo.")
        out.appendLine("- Ordonnée : ${f(w[0])} ; poids : ${w.drop(1).joinToString(", ") { String.format(Locale.ROOT, "%.4f", it) }}")
        out.appendLine("\nÀ recentrer : la note vaut 0 pour la moyenne des decks d'entraînement ; reporter `INTERCEPT = ${String.format(Locale.ROOT, "%.3f", w[0])}` et les poids dans `DeckRating`.")
        File(BalancePool.reportsDir(), "cineclap-deck-rating.md").writeText(out.toString())
        println(out)
    }

    private fun drawIds(decks: AiBenchDecks, r: Random): List<DeckCard> = decks.draw(r).map { DeckCard(it.id, false, 0, false) }

    private fun f(x: Double) = String.format(Locale.ROOT, "%.1f", x)

    private fun correlation(a: List<Double>, b: List<Double>): Double {
        val ma = a.average(); val mb = b.average()
        val cov = a.indices.sumOf { (a[it] - ma) * (b[it] - mb) }
        return cov / sqrt(a.sumOf { (it - ma) * (it - ma) } * b.sumOf { (it - mb) * (it - mb) })
    }

    /** Moindres carrés avec ordonnée ; équations normales (petit système), pivot de Gauss. */
    private fun ols(x: List<DoubleArray>, y: List<Double>): DoubleArray {
        val n = x[0].size + 1
        val a = Array(n) { DoubleArray(n + 1) }
        for (r in x.indices) {
            val row = doubleArrayOf(1.0) + x[r]
            for (i in 0 until n) { for (j in 0 until n) a[i][j] += row[i] * row[j]; a[i][n] += row[i] * y[r] }
        }
        for (i in 0 until n) a[i][i] += 1e-6
        for (c in 0 until n) {
            val p = (c until n).maxBy { kotlin.math.abs(a[it][c]) }
            a[c] = a[p].also { a[p] = a[c] }
            for (r in 0 until n) if (r != c) {
                val k = a[r][c] / a[c][c]
                for (j in c..n) a[r][j] -= k * a[c][j]
            }
        }
        return DoubleArray(n) { a[it][n] / a[it][it] }
    }
}
