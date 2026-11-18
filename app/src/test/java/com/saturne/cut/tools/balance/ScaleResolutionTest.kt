package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.stats.FormulaConfig
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Effet de l'échelle des stats (`statScale`) sur le nombre de cartes aux stats identiques. Désactivé par défaut :
 * `CINECLAP_SCALE=1 sh ./gradlew :app:cleanTestDebugUnitTest :app:testDebugUnitTest --tests '*ScaleResolutionTest*'`.
 * Écrit `app/build/reports/cineclap-scale.md`.
 */
class ScaleResolutionTest {
    @Test fun scaleResolution() {
        assumeTrue("désactivé (CINECLAP_SCALE)", System.getenv("CINECLAP_SCALE") == "1")
        val rows = BalancePool.loadRows()
        val out = StringBuilder("# Résolution des stats selon l'échelle\n\n")
        out.appendLine("| Échelle | Stat max (ATK ou PV) | Combinaisons ATK/PV/coût | Cartes uniques | Cartes en doublon | Plus gros groupe | Combinaisons avec décennie | En doublon avec décennie |")
        out.appendLine("|---|---|---|---|---|---|---|---|")
        for (scale in listOf(10.0, 15.0, 20.0, 25.0, 30.0, 40.0, 50.0)) {
            val pool = BalancePool(rows, FormulaConfig(statScale = scale))
            val films = pool.cards.filter { !it.isPerson }
            fun stats(withDecade: Boolean) = films.groupingBy { Triple(it.cost, it.film!!.atk to it.film!!.pv, if (withDecade) it.decade else 0) }.eachCount()
            val plain = stats(false)
            val dec = stats(true)
            fun pct(m: Map<*, Int>) = 100.0 * m.values.filter { it > 1 }.sum() / films.size
            val max = films.maxOf { maxOf(it.film!!.atk, it.film!!.pv) }
            out.appendLine(
                "| $scale | $max | ${plain.size} | ${plain.values.count { it == 1 }} | ${String.format(Locale.ROOT, "%.1f %%", pct(plain))} | ${plain.values.max()} | ${dec.size} | ${String.format(Locale.ROOT, "%.1f %%", pct(dec))} |",
            )
        }
        File(BalancePool.reportsDir(), "cineclap-scale.md").writeText(out.toString())
        println(out)
    }
}
