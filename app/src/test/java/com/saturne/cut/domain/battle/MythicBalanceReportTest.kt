package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.fixtures.MythicTestDecks
import com.saturne.cut.domain.battle.fixtures.RealBattleConfig
import com.saturne.cut.domain.battle.fixtures.RealDecks
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationSpec
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Équilibrage des mythiques : pour chaque mythique, un deck d'équilibrage où l'on échange son film de coût le plus proche contre la mythique,
 * face au même deck avec le même film mais sans capacité (mesure la valeur du pouvoir seul, coût et stats identiques) (IA tactique, salles réelles, camps échangés). Une mythique doit donner un net avantage stratégique.
 * Écrit app/build/reports/mythic-balance.txt. Réglage : -Dmythic.games=N (graines par deck, 100 par défaut).
 */
class MythicBalanceReportTest {
    private val games = System.getProperty("mythic.games")?.toInt() ?: 100

    /** Objectif de victoires selon le coût : une carte peu chère pèse moins sur la partie. */
    private fun targetFor(cost: Int): ClosedFloatingPointRange<Double> = when {
        cost <= 2 -> 53.0..60.0
        cost <= 4 -> 55.0..63.0
        else -> 58.0..70.0
    }

    private fun swap(deck: List<CardDef>, mythic: FilmDef): List<CardDef> {
        val films = deck.filterIsInstance<FilmDef>()
        val victim = films.minWith(compareBy<FilmDef> { Math.abs(it.cost - mythic.cost) }.thenBy { it.atk + it.pv })
        return deck.map { if (it === victim) mythic else it }
    }

    @Test fun writeMythicBalanceReport() {
        val mythics = MythicTestDecks.all.flatMap { it.cards }.filterIsInstance<FilmDef>().filter { it.ability != null }.distinctBy { it.id }
        val bases = RealDecks.all
        val config = RealBattleConfig.WITH_ROOMS
        val rows = mythics.map { m ->
            var wins = 0; var total = 0
            for ((k, base) in bases.withIndex()) {
                val r = BatchSimulator.run(SimulationSpec(games, 9000L + 1000 * k, swap(base.cards, m), swap(base.cards, m.copy(ability = null)), SmartAi(), SmartAi(), config))
                wins += r.wins1; total += r.games
            }
            Triple(m, wins.toDouble() / total, total)
        }.sortedByDescending { it.second }
        val out = StringBuilder("Taux de victoire du deck avec la mythique contre le même deck où la mythique n'a pas de capacité (50 % = capacité sans effet)\n")
        for ((m, rate, n) in rows) {
            val target = targetFor(m.cost)
            val percent = rate * 100
            val status = when {
                percent < target.start -> "SOUS"
                percent > target.endInclusive -> "AU-DESSUS"
                else -> "ok"
            }
            out.append("%5.1f %%  %-42s coût %d  %s  (%d parties)  objectif %.0f-%.0f %s\n".format(
                percent, m.name, m.cost, m.ability, n, target.start, target.endInclusive, status))
        }
        out.append("Moyenne : %.1f %%\n".format(rows.map { it.second }.average() * 100))
        val file = File(System.getProperty("user.dir"), "build/reports/mythic-balance.txt")
        file.parentFile.mkdirs()
        file.writeText(out.toString())
        println(out)
        assertTrue(file.length() > 0)
    }
}
