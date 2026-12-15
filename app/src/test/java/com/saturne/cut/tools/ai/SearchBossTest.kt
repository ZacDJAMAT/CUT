package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.ai.SearchAi
import com.saturne.cut.domain.battle.ai.SearchConfig
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.deck.DeckGenerator
import com.saturne.cut.tools.balance.BalancePool
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.random.Random

/**
 * Lot 3 de plan-ia-boss.md, désactivé par défaut : `CINECLAP_AI_SEARCH=1`. Variables : CINECLAP_AI_PAIRS (60),
 * CINECLAP_AI_BUDGETS (parties simulées par tour, « 50,200 »), CINECLAP_AI_VS (niveaux adverses, « 4,5 »).
 * Mêmes conditions que le lot 2 : decks de même note. Écrit `app/build/reports/cineclap-ai-search.md`.
 */
class SearchBossTest {
    /** La recherche joue des parties entières sans coup refusé, et deux fois la même partie donne le même résultat. */
    @Test fun searchPlaysLegalDeterministicGames() {
        val decks = AiBenchDecks.load()
        fun game(g: Int): String {
            val r = Random(g)
            val end = AiBench.play(
                decks.drawBattle(r), decks.drawBattle(r), SearchAi(SearchConfig(rollouts = 12, candidates = 6)),
                DifficultyLevel.TWO.ai(), RealBattleConfig.WITH_ROOMS, g.toLong(),
            )
            return end.outcome.toString()
        }
        repeat(4) { assertEquals(game(it), game(it)) }
    }

    private val config = RealBattleConfig.WITH_ROOMS

    /** Début du tour 4 : de l'énergie et des cartes en main, une vraie décision (au tour 1, rien n'est jouable). */
    private fun firstTurn(): BattleState {
        val decks = AiBenchDecks.load()
        val r = Random(5)
        val ai = GreedyAi()
        var state = BattleEngine.newGame(decks.drawBattle(r), decks.drawBattle(r), config, Random(5))
        repeat(3) {
            state = BattleEngine.beginTurn(state, config)
            val a = ai.plan(PlayerView.of(state, Side.A, config), r)
            val b = ai.plan(PlayerView.of(state, Side.B, config), r)
            state = (BattleEngine.resolveTurn(state, a, b, config) as TurnResolution.Resolved).state
        }
        return BattleEngine.beginTurn(state, config)
    }

    /** Lot 4 : la recherche rend un coup légal à l'échéance (au tour 4), même avec plusieurs fils. */
    @Test fun searchKeepsItsTimeBudget() {
        val state = firstTurn()
        val view = PlayerView.of(state, Side.B, config)
        for (millis in listOf(0L, 1_500L)) {
            val start = System.nanoTime()
            val plan = SearchAi(SearchConfig(maxMillis = millis, parallelism = 3)).plan(view, Random(1))
            val elapsed = (System.nanoTime() - start) / 1_000_000
            println("budget $millis ms : $elapsed ms")
            assertTrue("budget $millis ms, durée $elapsed ms", elapsed < millis + 2_500)
            assertNull(MoveValidator.validate(state, Side.B, plan, config))
        }
    }

    /** Lot 4 : interrompre le fil arrête la recherche, longtemps avant son échéance. */
    @Test fun searchStopsWhenInterrupted() {
        val view = PlayerView.of(firstTurn(), Side.B, config)
        var stopped: Throwable? = null
        val worker = Thread {
            try { SearchAi(SearchConfig(maxMillis = 60_000, parallelism = 2)).plan(view, Random(1)) } catch (e: Throwable) { stopped = e }
        }
        worker.start()
        Thread.sleep(700)
        val start = System.nanoTime()
        worker.interrupt()
        worker.join(5_000)
        val elapsed = (System.nanoTime() - start) / 1_000_000
        assertFalse("la recherche tourne encore", worker.isAlive)
        assertTrue("arrêt en $elapsed ms", elapsed < 3_000)
        assertTrue("$stopped", stopped is InterruptedException)
    }

    @Test fun search() {
        assumeTrue("désactivé (CINECLAP_AI_SEARCH)", System.getenv("CINECLAP_AI_SEARCH") == "1")
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 60
        val budgets = (System.getenv("CINECLAP_AI_BUDGETS") ?: "50,200").split(",").map { it.trim().toInt() }
        val versus = (System.getenv("CINECLAP_AI_VS") ?: "4,5").split(",").map { DifficultyLevel.of(it.trim().toInt()) }
        val decks = AiBenchDecks.load()
        val equalDecks = { r: Random ->
            val target = r.nextDouble(-100.0, 100.0)
            val a = DeckGenerator.generateNear(decks.pool, target, 10.0, r, allowMythic = true)
            val b = DeckGenerator.generateNear(decks.pool, target, 10.0, r, allowMythic = true)
            decks.battleOf(a.map { it.id }) to decks.battleOf(b.map { it.id })
        }
        val variants = (System.getenv("CINECLAP_AI_VARIANTS") ?: "base").split(",").map { it.trim() }
        fun search(variant: String, budget: Int): BattleAi {
            val strong = { StrategistAi() }
            val weak = { StrategistAi(StrategistAiConfig(opponentSamples = 0)) }
            return when (variant) {
                "base" -> SearchAi(SearchConfig(rollouts = budget))
                "light" -> SearchAi(SearchConfig(rollouts = budget), ownPolicy = weak(), responders = listOf(SmartAi(), GreedyAi(), StrategistAi(StrategistAiConfig(opponentSamples = 0), emptyList())))
                "ownStrong" -> SearchAi(SearchConfig(rollouts = budget), ownPolicy = strong())
                "oppStrong" -> SearchAi(SearchConfig(rollouts = budget), responders = listOf(strong()))
                "bothStrong" -> SearchAi(SearchConfig(rollouts = budget), ownPolicy = strong(), responders = listOf(strong()))
                "wide" -> SearchAi(SearchConfig(rollouts = budget, candidates = 80))
                "oppLevel" -> SearchAi(SearchConfig(rollouts = budget), responders = listOf(weak(), SmartAi()))
                // « t3000 » : recherche limitée à 3 s par tour sur un seul fil (un téléphone lent, à peu près)
                else -> if (variant.startsWith("t")) SearchAi(SearchConfig(maxMillis = variant.drop(1).toLong())) else error(variant)
            }
        }
        fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)
        val out = StringBuilder("# Recherche du boss 5 (lot 3)\n\n$pairs paires de decks de même note, 4 parties par paire.\n\n")
        out.appendLine("| Adversaire | Parties simulées par tour | Score de la recherche | Écart Elo | Calcul par partie (1 cœur) |")
        out.appendLine("|---|---|---|---|---|")
        for (variant in variants) for (level in versus) for (budget in budgets) {
            val t0 = System.nanoTime()
            val r = OracleBench.duel(
                decks, { search(variant, budget) }, { level.ai(0.0, 1) }, RealBattleConfig.WITH_ROOMS, pairs, 40_000L, equalDecks,
            )
            val perGame = (System.nanoTime() - t0) / 1e9 * Runtime.getRuntime().availableProcessors() / r.games
            val line = "| $variant, niveau ${level.number} | $budget | ${pct(r.score)} ± ${pct(r.margin)} | ${String.format(Locale.ROOT, "%+.0f", OracleBench.elo(r.score))} | ${String.format(Locale.ROOT, "%.1f", perGame)} s |"
            out.appendLine(line)
            println(line)
        }
        File(BalancePool.reportsDir(), "cineclap-ai-search.md").writeText(out.toString())
    }
}
