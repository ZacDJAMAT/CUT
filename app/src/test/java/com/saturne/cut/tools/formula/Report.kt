package com.saturne.cut.tools.formula

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt

object Report {
    private fun pct(x: Double) = if (x.isNaN()) "-" else String.format(Locale.ROOT, "%.1f%%", x * 100)
    private fun num(x: Double, d: Int = 2) = if (x.isNaN()) "-" else String.format(Locale.ROOT, "%.${d}f", x)
    private fun se(p: Double, n: Double) = sqrt(p * (1 - p) / n)

    fun summary(r: ScenarioResult): String = buildString {
        val g = r.games.toDouble()
        val nonDraw = (r.campA + r.campB).toDouble()
        appendLine("### ${r.name}")
        appendLine("- Parties : ${r.games} (miroir inclus). Concurrent 1 : ${pct(r.c1Wins / g)} ; concurrent 2 : ${pct(r.c2Wins / g)} ; égalités : ${pct(r.draws / g)}")
        appendLine("- Taux du concurrent 1 par bloc de graines : " + r.blockC1.joinToString(" / ") { pct(it) })
        appendLine("- Camp A : ${pct(r.campA / nonDraw)} des parties décidées (erreur type ±${num(se(r.campA / nonDraw, nonDraw) * 100)} pt)")
        appendLine("- Salles à égalité de PV : ${pct(r.roomsTied.toDouble() / r.roomsTotal)} ; parties avec une salle nulle : ${pct(r.gamesWithTiedRoom / (g))}")
        appendLine("- Part des PV de capture venant des réalisateurs : ${pct(r.captureDirectorPv.toDouble() / r.capturePv)}")
        appendLine("- Dégâts perdus (surplus) : ${pct(r.dmgLost.toDouble() / (r.dmgApplied + r.dmgLost))} des dégâts distribués")
        appendLine("- Énergie dépensée : ${pct(r.energySpent.toDouble() / r.energyAvail)} de l'énergie disponible")
        appendLine("- Sièges occupés par un flop en fin de partie : ${pct(r.seatsFlopped.toDouble() / r.seatsFilled)} ; camps ayant rempli leurs 4 sièges dans une salle : ${pct(r.fullSides.toDouble() / r.sidesTotal)}")
        appendLine("- Parties avec au moins un flop : ${pct(r.gamesWithFlop / g)}, premier flop au tour ${num(r.firstFlopTurnSum.toDouble() / r.gamesWithFlop.coerceAtLeast(1))} en moyenne")
        appendLine("- Cartes dépassant 99 en ATK ou PV : ${r.cardOverflow}")
        appendLine("- Écart de salles à la fin : ${num(r.roomsDiffSum / g)} en moyenne ; écart relatif de PV : ${pct(r.marginPvSum / g)}")
        val lead = (3..6).joinToString(" ; ") { t ->
            val d = r.leaderDecided[t].toDouble().coerceAtLeast(1.0)
            "tour $t : ${pct(r.leaderMatch[t] / d)} (à égalité ${pct(r.leaderTied[t] / d)})"
        }
        appendLine("- Le meneur à la fin du tour t gagne finalement : $lead")
    }

    fun costTable(a: Acc, title: String, labels: List<Pair<Int, String>>, costOf: (Int) -> Int, pOf: (Int) -> Int, eff: Double): String = buildString {
        appendLine("**$title**")
        appendLine()
        appendLine("| Case | Cartes dans decks | Victoire (dans le deck) | Victoire (posée) | Victoire (non posée) | Posée | Flop | ATK/PV nominaux | ATK engagée /carte-tour | PV fin /survivante | Valeur nominale /énergie |")
        appendLine("|---|---|---|---|---|---|---|---|---|---|---|")
        for ((i, label) in labels) {
            if (a.inDeck[i] == 0L) continue
            val pl = a.placed[i].toDouble().coerceAtLeast(1.0)
            val c = costOf(i)
            val nominal = a.nomValue[i] / a.energyPlaced[i].toDouble().coerceAtLeast(1.0)
            appendLine("| $label | ${a.inDeck[i]} | ${pct(a.winRateInDeck(i))} | ${pct(a.winRatePlaced(i))} | ${pct(a.winRateNotPlayed(i))} | ${pct(a.placed[i] / a.inDeck[i].toDouble())} | ${pct(a.flopRate(i))} | ${num(a.nomAtk[i] / pl, 1)}/${num(a.nomPv[i] / pl, 1)} | ${num(a.atkPerTurn(i))} | ${num(a.pvEndPerSurvivor(i), 1)} | ${num(nominal, 1)} |")
        }
        appendLine()
    }

    fun personTable(a: Acc, title: String, labels: List<Pair<Int, String>>): String = buildString {
        appendLine("**$title**")
        appendLine()
        appendLine("| Case | Dans decks | Victoire (dans le deck) | Victoire (posée) | Posée |")
        appendLine("|---|---|---|---|---|")
        for ((i, label) in labels) if (a.inDeck[i] > 0)
            appendLine("| $label | ${a.inDeck[i]} | ${pct(a.winRateInDeck(i))} | ${pct(a.winRatePlaced(i))} | ${pct(a.placed[i] / a.inDeck[i].toDouble())} |")
        appendLine()
    }

    fun peopleCount(r: ScenarioResult): String = buildString {
        appendLine("**Victoire selon le nombre de personnes et de réalisateurs dans le deck**")
        appendLine()
        appendLine("| Personnes | Réalisateurs | Decks | Victoire |")
        appendLine("|---|---|---|---|")
        for (p in 0..7) for (k in 0..7) if (r.byPDN[p * 8 + k] > 0)
            appendLine("| $p | $k | ${r.byPDN[p * 8 + k]} | ${pct(r.byPD[p * 8 + k] / r.byPDN[p * 8 + k])} |")
        appendLine()
        appendLine("Par nombre de personnes seul : " + (0..7).filter { r.byPersonsN[it] > 0 }.joinToString(" ; ") { "$it personnes : ${pct(r.byPersons[it] / r.byPersonsN[it])}" })
        appendLine()
    }

    /** Dispersion des taux de victoire par carte face au bruit attendu, plus top/bottom. */
    fun perCard(r: ScenarioResult, top: Int = 12): String = buildString {
        val a = r.card
        val rows = r.catalog.raws.indices.filter { a.inDeck[it] >= 200 }
        val rates = rows.map { a.winRateInDeck(it) }
        val mean = rates.average()
        val obsVar = rates.sumOf { (it - mean) * (it - mean) } / (rows.size - 1)
        val noiseVar = rows.sumOf { 0.25 / a.inDeck[it] } / rows.size // variance de partie ~0,25
        appendLine("**Carte par carte (${rows.size} cartes, au moins 200 apparitions ; moyenne ${pct(mean)})**")
        appendLine()
        appendLine("- Écart-type observé des taux de victoire par carte : ${num(sqrt(obsVar) * 100)} pt ; écart-type dû au seul hasard : ${num(sqrt(noiseVar) * 100)} pt ; écart-type réel estimé : ${num(sqrt((obsVar - noiseVar).coerceAtLeast(0.0)) * 100)} pt")
        appendLine()
        fun line(i: Int): String {
            val m = r.catalog.metas[i]
            val kind = if (m.isFilm) "film p${m.profile}" else "personne"
            val stats = if (m.isFilm) "${m.atk}/${m.pv}" else "+${m.bonusActor}/+${m.bonusDirector}"
            return "| coût ${m.cost} | $kind | $stats | rareté ${m.rarity} | ${a.inDeck[i]} | ${pct(a.winRateInDeck(i))} | ${pct(a.winRatePlaced(i))} |"
        }
        val sorted = rows.sortedBy { a.winRateInDeck(it) }
        appendLine("Dix meilleures :"); appendLine()
        appendLine("| Coût | Type | ATK/PV (ou bonus A/R) | Rareté | Apparitions | Victoire deck | Victoire posée |"); appendLine("|---|---|---|---|---|---|---|")
        sorted.takeLast(top).reversed().forEach { appendLine(line(it)) }
        appendLine(); appendLine("Dix pires :"); appendLine()
        appendLine("| Coût | Type | ATK/PV (ou bonus A/R) | Rareté | Apparitions | Victoire deck | Victoire posée |"); appendLine("|---|---|---|---|---|---|---|")
        sorted.take(top).forEach { appendLine(line(it)) }
        appendLine()
        // dominance par coût : meilleure/pire carte de chaque coût
        val gap = (1..5).joinToString(" ; ") { c ->
            val s = sorted.filter { r.catalog.metas[it].cost == c && r.catalog.metas[it].isFilm }
            if (s.isEmpty()) "coût $c : -" else "coût $c : ${pct(a.winRateInDeck(s.first()))} à ${pct(a.winRateInDeck(s.last()))}"
        }
        appendLine("Étendue par coût (films) : $gap")
        appendLine()
    }

    /** Régression linéaire par moindres carrés avec intercept ; renvoie coefficients et erreurs types. */
    fun regression(reg: Regression, names: List<String>): String = buildString {
        val n = reg.xs.size
        val p = names.size + 1
        val xtx = Array(p) { DoubleArray(p) }
        val xty = DoubleArray(p)
        for (k in 0 until n) {
            val x = DoubleArray(p) { if (it == 0) 1.0 else reg.xs[k][it - 1] }
            for (i in 0 until p) { xty[i] += x[i] * reg.ys[k]; for (j in 0 until p) xtx[i][j] += x[i] * x[j] }
        }
        val inv = invert(xtx) ?: return "régression singulière\n"
        val beta = DoubleArray(p) { i -> (0 until p).sumOf { j -> inv[i][j] * xty[j] } }
        var rss = 0.0
        for (k in 0 until n) {
            var pred = beta[0]
            for (i in 1 until p) pred += beta[i] * reg.xs[k][i - 1]
            rss += (reg.ys[k] - pred) * (reg.ys[k] - pred)
        }
        val s2 = rss / (n - p)
        appendLine("| Variable | Effet sur le résultat (échelle −1..+1, divisé par 2 = points de % de victoire) | Erreur type |")
        appendLine("|---|---|---|")
        for (i in 1 until p) appendLine("| ${names[i - 1]} | ${num(beta[i] / 2 * 100)} pt | ±${num(sqrt(s2 * inv[i][i]) / 2 * 100)} pt |")
        appendLine("| (intercept : avantage du camp A) | ${num(beta[0] / 2 * 100)} pt | ±${num(sqrt(s2 * inv[0][0]) / 2 * 100)} pt |")
    }

    private fun invert(m: Array<DoubleArray>): Array<DoubleArray>? {
        val n = m.size
        val a = Array(n) { i -> DoubleArray(2 * n) { j -> if (j < n) m[i][j] else if (j - n == i) 1.0 else 0.0 } }
        for (c in 0 until n) {
            var piv = c
            for (r in c until n) if (abs(a[r][c]) > abs(a[piv][c])) piv = r
            if (abs(a[piv][c]) < 1e-12) return null
            val t = a[c]; a[c] = a[piv]; a[piv] = t
            val d = a[c][c]
            for (j in 0 until 2 * n) a[c][j] /= d
            for (r in 0 until n) if (r != c) {
                val f = a[r][c]
                if (f != 0.0) for (j in 0 until 2 * n) a[r][j] -= f * a[c][j]
            }
        }
        return Array(n) { i -> DoubleArray(n) { j -> a[i][n + j] } }
    }
}
