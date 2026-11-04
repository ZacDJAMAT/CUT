package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import java.io.File
import java.util.Locale
import kotlin.random.Random

/** Jeux de scénarios de l'analyse de formule. Écrit des fragments Markdown dans app/build/reports. */
object Suite {
    val greedy: BattleAi = GreedyAi()
    private val seeds = longArrayOf(1_000L, 2_000_000L, 40_000_000L, 700_000_000L)

    fun reportsDir(): File = File(System.getProperty("user.dir"), "build/reports").also { it.mkdirs() }

    fun loadRaws(): List<RawCard>? {
        val f = File(reportsDir(), "cards-export.csv")
        return if (f.exists()) Catalog.loadCsv(f) else null
    }

    private fun spec(
        name: String, cat: Catalog, ds: DeckSpec, ai1: BattleAi, ai2: BattleAi, perBlock: Int,
        ds2: DeckSpec = ds, regression: Boolean = false, blocks: Int = 4,
    ) = ScenarioSpec(name, cat, DeckFactory(cat, ds), DeckFactory(cat, ds2), ai1, ai2, perBlock, seeds.copyOf(blocks), withRegression = regression)

    val palier1 = DeckSpec("palier 1", 3, 0, 0, false)
    val palier2 = DeckSpec("palier 2", 4, 1, 0, false)
    val palier3 = DeckSpec("palier 3", 5, 3, 1, false)
    val uniform = DeckSpec("courbe uniforme", 5, 12, 12, true, randomSplit = true)

    fun main(cat: Catalog, perBlock: Int): String = buildString {
        appendLine("## A. Decks aléatoires de la vraie base")
        val runs = listOf(
            spec("A1 palier 3, gloutonne contre gloutonne", cat, palier3, greedy, greedy, perBlock),
            spec("A2 palier 3, aléatoire contre aléatoire", cat, palier3, RandomAi, RandomAi, perBlock),
            spec("A3 palier 3, gloutonne contre aléatoire (c1 = gloutonne)", cat, palier3, greedy, RandomAi, perBlock),
            spec("A4 palier 1 (coût <= 3, ni épique), gloutonne contre gloutonne", cat, palier1, greedy, greedy, perBlock),
            spec("A5 palier 2 (coût <= 4, 1 épique max), gloutonne contre gloutonne", cat, palier2, greedy, greedy, perBlock),
            spec("A6 courbe uniforme sans plafond, gloutonne contre gloutonne", cat, uniform, greedy, greedy, perBlock, regression = true),
            spec("A7 courbe uniforme sans plafond, aléatoire contre aléatoire", cat, uniform, RandomAi, RandomAi, perBlock),
        )
        for (s in runs) {
            val r = ScenarioRunner.run(s)
            appendLine(Report.summary(r))
            appendLine(costDetail(r, cat.params))
            if (s.withRegression) {
                appendLine("**Régression : effet de remplacer une carte de coût 1 par la carte indiquée dans le deck (toutes choses égales)**")
                appendLine()
                appendLine(Report.regression(r.deckRegression, listOf("film coût 2", "film coût 3", "film coût 4", "film coût 5", "acteur", "réalisateur")))
                appendLine()
            }
        }
    }

    fun costDetail(r: ScenarioResult, p: FormulaParams): String = buildString {
        val pOf = { c: Int -> p.combatsByCost[c.coerceIn(1, 5)] }
        appendLine(Report.costTable(r.costFilm, "Films et séries par coût", (1..5).map { it to "coût $it" }, { it }, pOf, p.efficiency))
        appendLine(Report.costTable(r.profile, "Films par profil (tank < 0,4 <= équilibré <= 0,6 < canon)", listOf(0 to "tank", 1 to "équilibré", 2 to "canon"), { 1 }, { 4 }, p.efficiency))
        val cp = (1..5).flatMap { c -> (0..2).map { pr -> (c * 4 + pr) to "coût $c ${listOf("tank", "équilibré", "canon")[pr]}" } }
        appendLine(Report.costTable(r.costProfile, "Coût x profil", cp, { it / 4 }, { pOf(it / 4) }, p.efficiency))
        appendLine(Report.costTable(r.rarityF, "Films par rareté de la base", (1..4).map { it to listOf("", "commune", "rare", "épique", "légendaire")[it] }, { 1 }, { 4 }, p.efficiency))
        appendLine(Report.costTable(r.costU, "Coût x position dans la bande (bas / milieu / haut)", (1..5).flatMap { c -> (0..2).map { t -> (c * 3 + t) to "coût $c ${listOf("bas", "milieu", "haut")[t]}" } }, { it / 3 }, { pOf(it / 3) }, p.efficiency))
        val pk = (0..1).flatMap { k -> (1..5).map { c -> (k * 8 + c) to "${if (k == 0) "acteur" else "réalisateur"} coût $c" } }
        appendLine(Report.personTable(r.personCostKind, "Personnes par type et coût", pk))
        appendLine(Report.peopleCount(r))
    }

    fun sensitivity(raws: List<RawCard>, perBlock: Int): String = buildString {
        appendLine("## C. Sensibilité (courbe uniforme, gloutonne contre gloutonne)")
        val base = FormulaParams()
        val variants = listOf(
            "base (K=10, eff 0,6, var 15 %)" to base,
            "K=7" to base.copy(k = 7.0), "K=14" to base.copy(k = 14.0), "K=20" to base.copy(k = 20.0),
            "efficacité 0,4" to base.copy(efficiency = 0.4), "efficacité 0,8" to base.copy(efficiency = 0.8),
            "efficacité 1,0" to base.copy(efficiency = 1.0),
            "variation 0 %" to base.copy(variation = 0.0), "variation 30 %" to base.copy(variation = 0.30),
        )
        appendLine()
        appendLine(compactHeader())
        for ((name, p) in variants) {
            val cat = Catalog(raws, p)
            val r = ScenarioRunner.run(spec(name, cat, uniform, greedy, greedy, perBlock))
            appendLine(compactRow(name, r))
        }
        appendLine()
    }

    fun compactHeader(): String =
        "| Variante | Victoire par coût 1 / 2 / 3 / 4 / 5 | Flop (films) | Dégâts perdus | Salles nulles | Part réalisateurs | Camp A | Cartes > 99 | Meneur tour 4 gagne | Égalités |\n|---|---|---|---|---|---|---|---|---|---|"

    fun compactRow(name: String, r: ScenarioResult): String {
        fun p(x: Double) = String.format(Locale.ROOT, "%.1f%%", x * 100)
        val a = r.costFilm
        val byCost = (1..5).joinToString(" / ") { p(a.winRateInDeck(it)) }
        val flops = a.flops.sum().toDouble() / a.placed.sum()
        val d = r.leaderDecided[4].toDouble()
        return "| $name | $byCost | ${p(flops)} | ${p(r.dmgLost.toDouble() / (r.dmgApplied + r.dmgLost))} | ${p(r.roomsTied.toDouble() / r.roomsTotal)} | ${p(r.captureDirectorPv.toDouble() / r.capturePv)} | ${p(r.campA / (r.campA + r.campB).toDouble())} | ${r.cardOverflow} | ${p(r.leaderMatch[4] / d)} | ${p(r.draws.toDouble() / r.games)} |"
    }

    /** Decks mono-coût : un deck de films tous du même coût contre un autre. */
    fun archetypes(cat: Catalog, perBlock: Int): String = buildString {
        appendLine("## D. Decks mono-coût (8 films du même coût + 4 personnes de coût <= 3), gloutonne contre gloutonne")
        appendLine()
        val specs = (1..5).map { c -> DeckSpec("mono$c", 5, 12, 12, true, personCounts = intArrayOf(4), fixedFilmCost = c, maxPersonCost = 3) }
        appendLine("Taux de victoire de la ligne contre la colonne (miroir, camps échangés).")
        appendLine()
        appendLine("| Ligne \\ colonne | coût 1 | coût 2 | coût 3 | coût 4 | coût 5 | moyenne |")
        appendLine("|---|---|---|---|---|---|---|")
        for (i in 1..5) {
            val cells = (1..5).map { j ->
                if (i == j) null else {
                    val r = ScenarioRunner.run(spec("mono$i-$j", cat, specs[i - 1], greedy, greedy, perBlock, ds2 = specs[j - 1], blocks = 2))
                    (r.c1Wins + 0.5 * r.draws) / r.games
                }
            }
            val avg = cells.filterNotNull().average()
            appendLine("| coût $i | " + cells.joinToString(" | ") { it?.let { x -> String.format(Locale.ROOT, "%.1f%%", x * 100) } ?: "-" } + " | " + String.format(Locale.ROOT, "%.1f%%", avg * 100) + " |")
        }
        appendLine()
    }

    /** Analyse carte par carte sur un sous-ensemble équilibré (beaucoup d'apparitions par carte). */
    fun perCard(cat: Catalog, perBlock: Int): String = buildString {
        appendLine("## E. Carte par carte (sous-ensemble de 100 films par coût et 150 personnes, courbe uniforme)")
        val rnd = Random(77)
        val allowed = HashSet<Int>()
        for (c in 1..5) allowed += cat.metas.indices.filter { cat.metas[it].isFilm && cat.metas[it].cost == c }.shuffled(rnd).take(100)
        allowed += cat.metas.indices.filter { !cat.metas[it].isFilm }.shuffled(rnd).take(150)
        val ds = DeckSpec("sous-ensemble", 5, 12, 12, true, randomSplit = true, allowed = allowed)
        val r = ScenarioRunner.run(spec("E1 sous-ensemble", cat, ds, greedy, greedy, perBlock, blocks = 2))
        appendLine(Report.summary(r))
        appendLine(Report.perCard(r))
    }

    /** Pas de simulation : répartition des coûts et des profils, erreur d'arrondi par coût. */
    fun rounding(cat: Catalog): String = buildString {
        val p = cat.params
        appendLine("## B. Données et arrondi (sans simulation)")
        appendLine()
        val films = cat.metas.indices.filter { cat.metas[it].isFilm }
        val persons = cat.metas.indices.filter { !cat.metas[it].isFilm }
        appendLine("Cartes utilisées : ${films.size} films/séries, ${persons.size} personnes (mythiques exclus : leur capacité n'est pas modélisée).")
        appendLine()
        appendLine("| Coût | Films | Part des films | Tank / équilibré / canon | ATK = 0 | Erreur d'arrondi moyenne de la valeur | Erreur max | ATK min-max | PV min-max | Combinaisons ATK/PV distinctes |")
        appendLine("|---|---|---|---|---|---|---|---|---|---|")
        for (c in 1..5) {
            val ids = films.filter { cat.metas[it].cost == c }
            val errs = ids.map {
                val m = cat.metas[it]
                val v = m.pv + p.efficiency * p.combatsByCost[c] * m.atk
                val ideal = StatCalculator.value(c, m.u, p)
                kotlin.math.abs(v - ideal) / ideal
            }
            val prof = (0..2).map { pr -> ids.count { cat.metas[it].profile == pr } * 100.0 / ids.size }
            val atkMin = ids.minOf { cat.metas[it].atk }; val atkMax = ids.maxOf { cat.metas[it].atk }
            val pvMin = ids.minOf { cat.metas[it].pv }; val pvMax = ids.maxOf { cat.metas[it].pv }
            val combos = ids.map { cat.metas[it].atk to cat.metas[it].pv }.toSet().size
            appendLine("| $c | ${ids.size} | ${String.format(Locale.ROOT, "%.1f%%", ids.size * 100.0 / films.size)} | ${prof.joinToString(" / ") { String.format(Locale.ROOT, "%.0f%%", it) }} | ${ids.count { cat.metas[it].atk == 0 }} | ${String.format(Locale.ROOT, "%.1f%%", errs.average() * 100)} | ${String.format(Locale.ROOT, "%.0f%%", errs.max() * 100)} | $atkMin-$atkMax | $pvMin-$pvMax | $combos |")
        }
        appendLine()
        appendLine("Personnes par coût (part, bonus acteur A / réalisateur R) :")
        appendLine()
        for (c in 1..5) {
            val ids = persons.filter { cat.metas[it].cost == c }
            appendLine("- coût $c : ${ids.size} personnes (${String.format(Locale.ROOT, "%.1f%%", ids.size * 100.0 / persons.size)}), A de +${ids.minOf { cat.metas[it].bonusActor }} à +${ids.maxOf { cat.metas[it].bonusActor }}, R de +${ids.minOf { cat.metas[it].bonusDirector }} à +${ids.maxOf { cat.metas[it].bonusDirector }}")
        }
        appendLine()
    }
}
