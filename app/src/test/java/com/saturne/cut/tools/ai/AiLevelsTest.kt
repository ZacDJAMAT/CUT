package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.deck.DeckGenerator
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.random.Random

/** Niveaux de difficulté (CineClap/05-architecture/plan-ia.md, lot 4). */
class AiLevelsTest {
    private val decks = AiBenchDecks.load()

    /** composition-decks.md : le deck de l'IA respecte la structure du joueur, à tous les niveaux. */
    @Test fun everyGeneratedDeckFollowsTheStructure() {
        for (level in DifficultyLevel.entries) repeat(SEEDS) { seed ->
            val deck = DeckGenerator.generate(decks.pool, level.recipe, Random(seed))
            assertTrue("niveau ${level.number}, graine $seed", DeckRules.layout(deck).isComplete)
        }
    }

    @Test fun generationIsDeterministicAndVaried() {
        val recipe = DifficultyLevel.FIVE.recipe
        assertEquals(DeckGenerator.generate(decks.pool, recipe, Random(3)), DeckGenerator.generate(decks.pool, recipe, Random(3)))
        assertEquals(20, List(20) { DeckGenerator.generate(decks.pool, recipe, Random(it)).map { c -> c.id }.toSet() }.toSet().size)
    }

    /** mythiques : à partir du niveau 4 seulement. */
    @Test fun mythicsStartAtLevelFour() {
        for (level in DifficultyLevel.entries) {
            val mythics = List(50) { DeckGenerator.generate(decks.pool, level.recipe, Random(it)).count { c -> c.isMythic } }
            assertTrue("niveau ${level.number} : $mythics", mythics.all { it == if (level.number >= 4) 1 else 0 })
        }
    }

    /** Chaque niveau joue des parties entières sans coup refusé, salles à effet comprises. */
    @Test fun everyLevelPlaysLegalGames() {
        for (level in DifficultyLevel.entries) repeat(20) { game ->
            val random = Random(game)
            AiBench.play(
                decks.ofRecipe(level.recipe, random), decks.ofRecipe(level.recipe, random),
                level.ai(thinkingScale = 0.01), level.ai(thinkingScale = 0.01), RealBattleConfig.WITH_ROOMS, game.toLong(),
            )
        }
    }

    /**
     * Calibrage, désactivé par défaut : `CINECLAP_AI_LEVELS=1` (CINECLAP_AI_PAIRS : 1 000).
     * Écrit `app/build/reports/cineclap-ai-levels.md`. Cible : chaque niveau bat le précédent à 65-70 %.
     */
    @Test fun calibration() {
        assumeTrue("calibrage désactivé (CINECLAP_AI_LEVELS)", System.getenv("CINECLAP_AI_LEVELS") == "1")
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 1_000
        val seed = System.getenv("CINECLAP_AI_SEED")?.toLong() ?: 40_000L
        val config = RealBattleConfig.WITH_ROOMS
        fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)
        val same = StrategistAi(StrategistAiConfig(opponentSamples = 0))
        val out = StringBuilder("# Calibrage des niveaux\n\n$pairs paires de decks, 2 parties par paire.\n\n")
        out.appendLine("| Duel | Niveau complet | Deck seul (même jeu) | Jeu seul (mêmes decks) |")
        out.appendLine("|---|---|---|---|")
        for (i in 1 until DifficultyLevel.entries.size) {
            val high = DifficultyLevel.entries[i]
            val low = DifficultyLevel.entries[i - 1]
            val own = Pair<(Random) -> List<com.saturne.cut.domain.battle.model.CardDef>, (Random) -> List<com.saturne.cut.domain.battle.model.CardDef>>(
                { decks.ofRecipe(high.recipe, it) }, { decks.ofRecipe(low.recipe, it) },
            )
            val full = AiBench.duel(decks, high.legacyAi(), low.legacyAi(), config, pairs, baseSeed = seed, ownDecks = own)
            val deckOnly = AiBench.duel(decks, same, same, config, pairs, baseSeed = seed, ownDecks = own)
            val brainOnly = AiBench.duel(decks, high.legacyAi(), low.legacyAi(), config, pairs / 2, baseSeed = seed)
            out.appendLine("| ${high.number} contre ${low.number} | ${pct(full.score)} ± ${pct(full.margin)} | ${pct(deckOnly.score)} | ${pct(brainOnly.score)} |")
        }
        File(BalancePool.reportsDir(), "cineclap-ai-levels.md").writeText(out.toString())
        println(out)
    }

    private companion object { const val SEEDS = 10_000 }
}
