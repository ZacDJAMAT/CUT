package com.saturne.cut.tools.balance

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

/** Mise en forme Markdown des résultats d'équilibrage. Objectifs : CineClap/03-stats/calcul-stats.md, « Objectifs mesurables ». */
object BalanceReport {
    fun pct(x: Double): String = if (x.isNaN()) "-" else String.format(Locale.ROOT, "%.1f %%", x * 100)

    /** Intervalle de confiance à 95 % (en points) d'un taux mesuré sur [n] parties. */
    private fun ci95(p: Double, n: Long): String = String.format(Locale.ROOT, "± %.1f", 196 * sqrt(p * (1 - p) / n.coerceAtLeast(1)))

    fun header(): String =
        "| Confrontation | Parties | Victoires c1 | Nulles | Salles nulles | Paires 35-65 % | Paires 20-80 % | Paires > 80 % ou < 20 % | Le favori perd | Bruit attendu | Hors style | Durée |\n" +
            "|---|---|---|---|---|---|---|---|---|---|---|---|"

    /**
     * Une ligne par confrontation. « Le favori perd » : part des parties perdues par le deck favori de chaque paire.
     * « Bruit attendu » : écart moyen à 50 % qu'auraient des paires parfaitement égales, mesurées sur autant de parties.
     */
    fun row(r: MatchupResult): String {
        val rates = r.pairRates
        val n = rates.size.coerceAtLeast(1).toDouble()
        val within35 = rates.count { it in 0.35..0.65 } / n
        val within20 = rates.count { it in 0.2..0.8 } / n
        val extreme = rates.count { it > 0.8 || it < 0.2 } / n
        val favouriteLoses = rates.sumOf { minOf(it, 1 - it) } / n
        val gamesPerPair = r.games / rates.size.coerceAtLeast(1)
        val noise = 0.5 / sqrt(gamesPerPair.toDouble()) * sqrt(2 / Math.PI)
        val spread = rates.sumOf { abs(it - 0.5) } / n
        return "| ${r.matchup.name} | ${r.games} | ${pct(r.winRate1)} ${ci95(r.winRate1, r.games)} | ${pct(r.draws.toDouble() / r.games)} | " +
            "${pct(r.roomsTied.toDouble() / r.roomsTotal)} | ${pct(within35)} | ${pct(within20)} | ${pct(extreme)} | ${pct(favouriteLoses)} | " +
            "${pct(noise)} (mesuré ${pct(spread)}) | ${r.fallbacks} | ${String.format(Locale.ROOT, "%.1f", r.elapsedMs / 1000.0)} s |"
    }

    fun table(results: List<MatchupResult>): String = buildString {
        appendLine(header())
        results.forEach { appendLine(row(it)) }
    }

    /**
     * Synergies : taux de victoire du deck avec synergies (concurrent 1) et, par partie, les films de saga et les films avec une
     * personne liée qui sont réellement ensemble dans une salle en fin de partie, pour chaque deck (avec / sans synergies).
     */
    fun synergyTable(results: List<MatchupResult>): String = buildString {
        fun avg(v: Long, games: Long) = String.format(Locale.ROOT, "%.2f", v.toDouble() / games.coerceAtLeast(1))
        appendLine(
            "| Confrontation | Victoires du deck avec synergies | Films de saga actifs par partie (avec / sans) | " +
                "Idéalement, partenaire vivant dans n'importe quelle salle | Films avec personne liée par partie (avec / sans) |",
        )
        appendLine("|---|---|---|---|---|")
        for (r in results) {
            appendLine(
                "| ${r.matchup.name} | ${pct(r.winRate1)} ${ci95(r.winRate1, r.games)} | " +
                    "${avg(r.sagaFilms[0], r.games)} / ${avg(r.sagaFilms[1], r.games)} | ${avg(r.sagaFilmsAnyRoom[0], r.games)} | " +
                    "${avg(r.linkedFilms[0], r.games)} / ${avg(r.linkedFilms[1], r.games)} |",
            )
        }
    }

    /** Taux de victoire des decks qui contiennent la carte, taux de pose et de flop, par coût et catégorie. */
    fun categories(r: MatchupResult): String = buildString {
        appendLine("**Films par coût et profil** (victoire du deck qui contient la carte / posée / flop une fois posée)")
        appendLine()
        appendLine(costTable(r.filmShape, listOf("tank", "équilibré", "canon de verre")))
        appendLine("**Films par coût et position dans la bande de notoriété**")
        appendLine()
        appendLine(costTable(r.filmBand, listOf("bas", "milieu", "haut")))
        // Les deux decks ont les mêmes emplacements de personnes (même gabarit) : leur taux de victoire vaut 50 % par construction,
        // seul le taux de pose est informatif.
        appendLine("**Personnes par type et coût** (part des personnes du deck effectivement posées)")
        appendLine()
        appendLine("| Type | coût 1 | coût 2 | coût 3 | coût 4 | coût 5 |")
        appendLine("|---|---|---|---|---|---|")
        for ((k, label) in listOf("acteur", "réalisateur").withIndex()) {
            appendLine("| $label | " + (1..5).joinToString(" | ") { c -> pct(r.personKind.placeRate(k * MatchupResult.COST_BINS + c)) } + " |")
        }
        appendLine()
        appendLine("Personnes par bande : " + listOf("bas", "milieu", "haut").withIndex().joinToString(", ") { (t, l) -> "$l ${pct(r.personBand.winRate(t))}" })
        appendLine()
    }

    private fun cell(s: CategoryStats, bin: Int): String =
        if (s.inDeck[bin] == 0L) "-"
        else "${pct(s.winRate(bin))} / ${pct(s.placeRate(bin))} / ${pct(s.flopRate(bin))} (n=${s.inDeck[bin]})"

    private fun costTable(s: CategoryStats, columns: List<String>): String = buildString {
        appendLine("| Coût | " + columns.joinToString(" | ") + " |")
        appendLine("|---" + "|---".repeat(columns.size) + "|")
        for (c in 1..5) appendLine("| $c | " + columns.indices.joinToString(" | ") { cell(s, c * 3 + it) } + " |")
    }

    /** Matrice ligne contre colonne (taux de victoire de la ligne) et moyenne contre le reste. */
    fun matrix(labels: List<String>, rate: (Int, Int) -> Double?): String = buildString {
        appendLine("| Ligne \\ colonne | " + labels.joinToString(" | ") + " | moyenne |")
        appendLine("|---" + "|---".repeat(labels.size + 1) + "|")
        for (i in labels.indices) {
            val cells = labels.indices.map { j -> if (i == j) null else rate(i, j) }
            val avg = cells.filterNotNull().average()
            appendLine("| ${labels[i]} | " + cells.joinToString(" | ") { it?.let(::pct) ?: "-" } + " | ${pct(avg)} |")
        }
    }
}
