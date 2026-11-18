package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.stats.FormulaConfig
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/**
 * Recherche en grille des réglages de la formule (étape 3 du plan d'équilibrage, journal du 2026-11-17).
 * Objectifs (calcul-stats.md, « Objectifs mesurables ») : tank contre canon de verre à 50 %, haut contre bas de bande
 * entre 55 et 70 % (70 % maximum, révisé de 65 % le 2026-11-18 pour des bonus de personnes plus variés), acteurs contre réalisateurs à 50 %, 4 contre 6 personnes proche de 50 %.
 */
class BalanceTuning(private val rows: List<BalanceRow>, private val ai: BattleAi, private val pairs: Int, private val seeds: Int) {
    /** Mesures d'un réglage, en taux de victoire du premier deck nommé. */
    class Score(
        val config: FormulaConfig,
        val tankVsGlass: Double,
        val highVsLow: Double,
        val actorsVsDirectors: Double,
        val fourVsSix: Double,
        val maxStat: Int,
    ) {
        /** Pénalité en points de pourcentage (0 = tous les objectifs tenus). */
        val penalty: Double
            get() = 2 * abs(tankVsGlass - 0.5) * 100 +
                2 * maxOf(0.0, highVsLow - BAND_MAX) * 100 + maxOf(0.0, BAND_MIN - highVsLow) * 100 +
                abs(actorsVsDirectors - 0.5) * 100 +
                0.5 * maxOf(0.0, abs(fourVsSix - 0.5) - 0.05) * 100 +
                if (maxStat > MAX_NUMBER) 1_000.0 else 0.0

        fun label(): String = String.format(
            Locale.ROOT, "eff %.2f, var %.2f, curseur %.2f-%.2f, acteurs x%.2f, réalisateurs x%.2f",
            config.efficiency, config.variation, config.shareMin, config.shareMax, config.actorMultiplier, config.directorMultiplier,
        )
    }

    private val uniform = TemplateSource("courbe uniforme 1-5", 5, naturalCurve = false)
    private val four = TemplateSource("palier 3, 4 personnes", 5, naturalCurve = true, persons = listOf(4))
    private val six = TemplateSource("palier 3, 6 personnes", 5, naturalCurve = true, persons = listOf(6))

    fun measure(config: FormulaConfig): Score {
        val pool = BalancePool(rows, config)
        val maxStat = pool.cards.maxOf { c -> c.film?.let { maxOf(it.atk, it.pv) } ?: 0 }
        BalanceRunner(pool).use { runner ->
            fun rate(m: Matchup) = runner.run(m).winRate1
            return Score(
                config,
                tankVsGlass = rate(Matchup("tank-canon", uniform, DeckStyle.TANK, DeckStyle.GLASS, ai, ai, pairs, seeds)),
                highVsLow = rate(Matchup("haut-bas", uniform, DeckStyle.HIGH_BAND, DeckStyle.LOW_BAND, ai, ai, pairs, seeds)),
                actorsVsDirectors = rate(
                    Matchup(
                        "acteurs-réalisateurs", four, DeckStyle.ANY, DeckStyle.ANY, ai, ai, pairs, seeds,
                        template1 = { t, _ -> t.allActors() }, template2 = { t, _ -> t.allDirectors() },
                    ),
                ),
                fourVsSix = rate(
                    Matchup(
                        "4-6 personnes", four, DeckStyle.ANY, DeckStyle.ANY, ai, ai, pairs, seeds,
                        template2 = { _, rng: Random -> six.draw(pool, rng) },
                    ),
                ),
                maxStat = maxStat,
            )
        }
    }

    /**
     * Deuxième grille (la première, efficacité 1,2 à 0,5 et variation 15 à 5 %, a montré qu'il fallait descendre plus bas
     * en efficacité et renforcer les personnes) : efficacité, variation, plancher du curseur, bonus des personnes.
     */
    fun grid(base: FormulaConfig = FormulaConfig()): List<FormulaConfig> = buildList {
        for (eff in listOf(0.6, 0.5, 0.4, 0.3))
            for (variation in listOf(0.05, 0.07))
                for (shareMin in listOf(0.2, 0.3))
                    for (actor in listOf(1.25, 1.75, 2.25))
                        for (director in listOf(1.0, 1.5, 2.0))
                            add(
                                base.copy(
                                    efficiency = eff, variation = variation, shareMin = shareMin,
                                    actorMultiplier = actor, directorMultiplier = director,
                                ),
                            )
    }

    /** Finalistes de la deuxième grille, à mesurer avec plus de parties. */
    fun finalists(base: FormulaConfig = FormulaConfig()): List<FormulaConfig> = listOf(
        base.copy(efficiency = 0.4, variation = 0.05, shareMin = 0.2, actorMultiplier = 2.25, directorMultiplier = 1.5),
        base.copy(efficiency = 0.4, variation = 0.07, shareMin = 0.2, actorMultiplier = 2.25, directorMultiplier = 1.5),
        base.copy(efficiency = 0.35, variation = 0.06, shareMin = 0.2, actorMultiplier = 2.0, directorMultiplier = 1.5),
        base.copy(efficiency = 0.4, variation = 0.06, shareMin = 0.2, actorMultiplier = 2.0, directorMultiplier = 1.25),
    )

    fun report(scores: List<Score>, top: Int = 15): String = buildString {
        val p = BalanceReport::pct
        appendLine("| Réglage | Pénalité | Tank contre canon | Haut contre bas | Acteurs contre réalisateurs | 4 contre 6 personnes | Stat max |")
        appendLine("|---|---|---|---|---|---|---|")
        for (s in scores.sortedBy { it.penalty }.take(top)) {
            appendLine("| ${s.label()} | ${String.format(Locale.ROOT, "%.1f", s.penalty)} | ${p(s.tankVsGlass)} | ${p(s.highVsLow)} | ${p(s.actorsVsDirectors)} | ${p(s.fourVsSix)} | ${s.maxStat} |")
        }
    }

    companion object {
        const val BAND_MAX = 0.70
        const val BAND_MIN = 0.55
        const val MAX_NUMBER = 99
    }
}
