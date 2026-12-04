package com.saturne.cut.tools.ai

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.ai.StrategistAi
import com.saturne.cut.domain.battle.ai.StrategistAiConfig
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RoomInfo
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.tools.balance.BalancePool
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale
import kotlin.random.Random

/**
 * Mesures de référence des IA (CineClap/05-architecture/plan-ia.md, lot 0). Désactivé par défaut :
 * `CINECLAP_AI_BENCH=1 sh ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*AiBaselineTest*'`
 * CINECLAP_AI_PAIRS : paires de decks par duel (1 000). Écrit `app/build/reports/cineclap-ai-bench.md`.
 */
class AiBaselineTest {
    private fun pct(x: Double) = String.format(Locale.ROOT, "%.1f %%", x * 100)
    private fun ms(x: Double) = String.format(Locale.ROOT, "%.2f ms", x)

    @Test fun baseline() {
        assumeTrue("mesure désactivée (CINECLAP_AI_BENCH)", System.getenv("CINECLAP_AI_BENCH") == "1")
        val pairs = System.getenv("CINECLAP_AI_PAIRS")?.toInt() ?: 1_000
        val decks = AiBenchDecks.load()
        val rooms = RealBattleConfig.WITH_ROOMS
        val out = StringBuilder("# Banc d'essai des IA\n\n$pairs paires de decks par duel, 4 parties par paire (decks et camps échangés).\n")
        out.appendLine("Score : victoire 1, égalité 0,5.\n")
        out.appendLine("## Duels\n")
        out.appendLine("| Duel (score de la première) | Salles | Score | Intervalle à 95 % | Parties |")
        out.appendLine("|---|---|---|---|---|")
        val duels = listOf(
            Triple("gloutonne contre aléatoire", GreedyAi() to RandomAi, rooms),
            Triple("tactique contre aléatoire", SmartAi() to RandomAi, rooms),
            Triple("tactique contre gloutonne", SmartAi() to GreedyAi(), rooms),
            Triple("tactique contre gloutonne", SmartAi() to GreedyAi(), BattleConfig()),
            Triple("stratège contre gloutonne", StrategistAi() to GreedyAi(), rooms),
            Triple("stratège contre tactique", StrategistAi() to SmartAi(), rooms),
            Triple("stratège contre stratège sans anticipation", StrategistAi() to StrategistAi(StrategistAiConfig(opponentSamples = 0)), rooms),
        )
        val results = duels.map { (name, ais, config) ->
            val r = AiBench.duel(decks, ais.first, ais.second, config, pairs)
            val label = if (config === rooms) "à effet" else "neutres"
            out.appendLine("| $name | $label | ${pct(r.score)} | ± ${pct(r.margin)} | ${r.games} |")
            r
        }

        out.appendLine("\n## Tactique contre gloutonne, salle par salle\n")
        out.appendLine("Parties où la salle est présente ; quelques centaines par salle, donc plusieurs points de bruit.\n")
        out.appendLine("| Salle | Score de la tactique | Parties |")
        out.appendLine("|---|---|---|")
        for ((effect, tally) in results[2].byRoom.entries.sortedBy { it.value.score }) {
            out.appendLine("| ${RoomInfo.of(effect).cinemaName} | ${pct(tally.score)} | ${tally.games} |")
        }

        out.appendLine("\n## Temps par tour (sur cette machine, pas sur un téléphone)\n")
        out.appendLine("| IA | moyenne | 95e centile | maximum |")
        out.appendLine("|---|---|---|---|")
        for ((name, ai) in listOf("gloutonne" to GreedyAi(), "tactique" to SmartAi(), "stratège" to StrategistAi())) {
            val timed = TimedAi(ai)
            val random = Random(7)
            val matchups = List(TIMED_GAMES) { decks.drawBattle(random) to decks.drawBattle(random) }
            // Échauffement de la machine virtuelle avant la mesure
            repeat(2) { pass ->
                if (pass == 1) timed.reset()
                matchups.forEachIndexed { i, (a, b) -> AiBench.play(a, b, timed, timed, rooms, i.toLong()) }
            }
            val (mean, p95, max) = timed.summary()
            out.appendLine("| $name | ${ms(mean)} | ${ms(p95)} | ${ms(max)} |")
        }
        File(BalancePool.reportsDir(), "cineclap-ai-bench.md").writeText(out.toString())
        println(out)
    }

    private companion object { const val TIMED_GAMES = 100 }
}
