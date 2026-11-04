package com.saturne.cut.tools.formula

import java.util.Locale

/** Corrections candidates de la formule, testées sur deux familles de decks. */
object FixSuite {
    private val base = FormulaParams()

    private fun scale(vararg pairs: Pair<Int, Double>): DoubleArray {
        val a = DoubleArray(6) { 1.0 }
        for ((c, v) in pairs) a[c] = v
        return a
    }

    val variants: List<Pair<String, FormulaParams>> = listOf(
        "0. formule actuelle" to base,
        "1. efficacité 0,6 -> 0,8" to base.copy(efficiency = 0.8),
        "2. valeur du coût 5 -15 %" to base.copy(valueScale = scale(5 to 0.85)),
        "3. valeur du coût 1 +30 %" to base.copy(valueScale = scale(1 to 1.3)),
        "4. personnes coût 4-5 : bonus x1,5" to base.copy(personHighCostScale = 1.5),
        "5. toutes les personnes x1,3" to base.copy(personScale = 1.3),
        "6. toutes les personnes x1,3 et coût 4-5 x1,5" to base.copy(personScale = 1.3, personHighCostScale = 1.5),
        "7. combo : eff 0,8 + coût 5 -15 % + personnes x1,3 (coût 4-5 x1,5)" to
            base.copy(efficiency = 0.8, valueScale = scale(5 to 0.85), personScale = 1.3, personHighCostScale = 1.5),
        "12. acteurs x1,5 (réalisateurs inchangés)" to base.copy(actorScale = 1.5),
        "13. acteurs x2" to base.copy(actorScale = 2.0),
        "14. combo C : eff 0,8 + coût 5 -15 % + coût 1 +30 % + acteurs x2 + coût 4-5 des personnes x1,5" to
            base.copy(efficiency = 0.8, valueScale = scale(1 to 1.3, 5 to 0.85), actorScale = 2.0, personHighCostScale = 1.5),
        "9. toutes les personnes x2" to base.copy(personScale = 2.0),
        "10. toutes les personnes x3" to base.copy(personScale = 3.0),
        "11. combo B : eff 0,8 + coût 5 -15 % + coût 1 +30 % + personnes x2" to
            base.copy(efficiency = 0.8, valueScale = scale(1 to 1.3, 5 to 0.85), personScale = 2.0),
        "8. combo + coût 1 +30 %" to
            base.copy(efficiency = 0.8, valueScale = scale(1 to 1.3, 5 to 0.85), personScale = 1.3, personHighCostScale = 1.5),
    )

    private fun p(x: Double) = String.format(Locale.ROOT, "%.1f%%", x * 100)

    private fun header() =
        "| Variante | Victoire par coût 1 / 2 / 3 / 4 / 5 | Flop coût 1 | Flop total | Dégâts perdus | Salles nulles | Parties nulles | Decks à 4 personnes (vs 6) | Personnes coût 1-2 / coût 4-5 | Acteurs / réalisateurs | Part réalisateurs |\n|---|---|---|---|---|---|---|---|---|---|---|"

    private fun row(name: String, r: ScenarioResult): String {
        val a = r.costFilm
        val byCost = (1..5).joinToString(" / ") { p(a.winRateInDeck(it)) }
        val flops = a.flops.sum().toDouble() / a.placed.sum()
        val pc = r.personCostKind
        fun grp(costs: IntRange): Double {
            var w = 0.0; var n = 0L
            for (k in 0..1) for (c in costs) { w += pc.winsInDeck[k * 8 + c]; n += pc.inDeck[k * 8 + c] }
            return w / n
        }
        val p4 = r.byPersons[4] / r.byPersonsN[4]
        fun kind(k: Int): Double = (1..5).sumOf { pc.winsInDeck[k * 8 + it] } / (1..5).sumOf { pc.inDeck[k * 8 + it] }
        return "| $name | $byCost | ${p(a.flopRate(1))} | ${p(flops)} | ${p(r.dmgLost.toDouble() / (r.dmgApplied + r.dmgLost))} | ${p(r.roomsTied.toDouble() / r.roomsTotal)} | ${p(r.draws.toDouble() / r.games)} | ${p(p4)} | ${p(grp(1..2))} / ${p(grp(4..5))} | ${p(kind(0))} / ${p(kind(1))} | ${p(r.captureDirectorPv.toDouble() / r.capturePv)} |"
    }

    fun run(raws: List<RawCard>, perBlock: Int): String = buildString {
        for ((title, ds) in listOf("courbe uniforme (cartes de coût 1 à 5 à parts égales)" to Suite.uniform, "palier 3 (distribution naturelle de la base)" to Suite.palier3)) {
            appendLine("## F. Corrections testées, $title, gloutonne contre gloutonne")
            appendLine()
            appendLine(header())
            for ((name, params) in variants) {
                val cat = Catalog(raws, params)
                val spec = ScenarioSpec(name, cat, DeckFactory(cat, ds), DeckFactory(cat, ds), Suite.greedy, Suite.greedy, perBlock, longArrayOf(11_000L, 222_000_000L, 3_330_000_000L, 44_000_000L))
                val r = ScenarioRunner.run(spec)
                appendLine(row(name, r))
            }
            appendLine()
        }
    }
}
