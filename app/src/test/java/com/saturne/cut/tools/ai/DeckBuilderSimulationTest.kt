package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.deck.BuilderWeights
import com.saturne.cut.domain.deck.DeckBuilder
import com.saturne.cut.domain.deck.DeckRules
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.random.Random

/**
 * Force des decks du constructeur automatique, désactivé par défaut : `CINECLAP_DECK_BUILDER=1` (CINECLAP_AI_PAIRS : 500).
 * Le deck construit dans une collection tirée au hasard affronte un deck rempli au hasard dans une collection de même taille.
 * Écrit `app/build/reports/cineclap-deck-builder.md`.
 */
class DeckBuilderSimulationTest {
    private val statsOnly = BuilderWeights(
        linkChance = 0.0, sagaChance = 0.0, expensiveSagaChance = 0.0, mythicAbility = 0.0, roleImbalance = 0.0, atkShareImbalance = 0.0,
    )

    @Test fun builtDecksAgainstRandomDecks() {
        assumeTrue("mesure désactivée (CINECLAP_DECK_BUILDER)", System.getenv("CINECLAP_DECK_BUILDER") == "1")
        val decks = AiBenchDecks.load()
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 500
        val out = StringBuilder("# Constructeur automatique\n\n$pairs paires par ligne.\n\n| Collection (cartes) | Contre un deck au hasard | Contre la note des seules stats | Construction moyenne |\n|---|---|---|---|\n")
        for (size in listOf(60, 200, 1_000)) {
            var nanos = 0L
            var built = 0
            fun build(random: Random, weights: BuilderWeights = BuilderWeights()): List<CardDef> {
                while (true) {
                    val owned = decks.collection(size, random)
                    val start = System.nanoTime()
                    val deck = DeckBuilder.complete(emptyList(), owned.map(decks::builderCard), weights) ?: continue
                    synchronized(this) { nanos += System.nanoTime() - start; built++ }
                    check(DeckRules.layout(deck.map { it.card }).isComplete)
                    return decks.battle(deck.map { card -> owned.first { it.id == card.id } })
                }
            }
            // Le deck adverse : tiré d'une collection de même taille, cases remplies au hasard
            fun draw(random: Random): List<CardDef> {
                while (true) {
                    val owned = decks.collection(size, random)
                    return decks.battle(decks.randomDeck(owned, random) ?: continue)
                }
            }
            val ai = SmartAi()
            val result = AiBench.duel(
                decks, ai, ai, RealBattleConfig.WITH_ROOMS, pairs,
                ownDecks = Pair<(Random) -> List<CardDef>, (Random) -> List<CardDef>>({ build(it) }, { draw(it) }),
            )
            // La même collection des deux côtés : la note complète contre la note des seules stats
            val collectionSeed = ThreadLocal<Int>()
            val synergy = AiBench.duel(
                decks, ai, ai, RealBattleConfig.WITH_ROOMS, pairs,
                ownDecks = Pair<(Random) -> List<CardDef>, (Random) -> List<CardDef>>(
                    { random -> random.nextInt().also(collectionSeed::set).let { build(Random(it)) } },
                    { build(Random(collectionSeed.get()!!), statsOnly) },
                ),
            )
            out.appendLine(
                String.format(
                    Locale.ROOT, "| %d | %.1f %% ± %.1f | %.1f %% ± %.1f | %.0f ms |", size, result.score * 100, result.margin * 100,
                    synergy.score * 100, synergy.margin * 100, nanos / 1e6 / built,
                ),
            )
        }
        File(BalancePool.reportsDir(), "cineclap-deck-builder.md").writeText(out.toString())
        println(out)
    }
}
