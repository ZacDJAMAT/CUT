package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.ai.SmartAi
import com.saturne.cut.domain.battle.catalog.MythicTestDecks
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.sim.BatchSimulator
import com.saturne.cut.domain.battle.sim.SimulationSpec
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Puissance totale d'une carte (stats + pouvoir) : le deck où elle remplace le film de coût le plus proche, face au deck d'origine.
 * Sert à comparer les mythiques entre elles et à des films non mythiques de même coût (référence : le plus fort par coût).
 * Écrit app/build/reports/mythic-power.txt. Réglage : -Dmythic.games=N.
 */
class MythicPowerReportTest {
    private val games = System.getProperty("mythic.games")?.toInt() ?: 100

    private fun swap(deck: List<CardDef>, card: FilmDef): List<CardDef> {
        val films = deck.filterIsInstance<FilmDef>().filter { it.id != card.id }
        val victim = films.minWith(compareBy<FilmDef> { Math.abs(it.cost - card.cost) }.thenBy { it.atk + it.pv })
        return deck.map { if (it === victim) card else it }
    }

    private fun rate(card: FilmDef): Double {
        var wins = 0; var total = 0
        for ((k, base) in RealDecks.all.withIndex()) {
            val r = BatchSimulator.run(SimulationSpec(games, 4000L + 1000 * k, swap(base.cards, card), base.cards, SmartAi(), SmartAi(), RealBattleConfig.WITH_ROOMS))
            wins += r.wins1; total += r.games
        }
        return wins * 100.0 / total
    }

    @Test fun writeMythicPowerReport() {
        val mythics = MythicTestDecks.all.flatMap { it.cards }.filterIsInstance<FilmDef>().filter { it.ability != null }.distinctBy { it.id }
        val normals = RealDecks.all.flatMap { it.cards }.filterIsInstance<FilmDef>().filter { it.ability == null }.distinctBy { it.id }
        val out = StringBuilder("Victoires du deck où la carte remplace un film de coût proche, face au deck d'origine (50 % = aussi bon que l'existant)\n")
        for (cost in 1..6) {
            val ref = normals.filter { it.cost == cost }.maxByOrNull { it.atk + it.pv }
            if (ref != null) out.append("REF coût %d  %5.1f %%  %-40s %d/%d (non mythique le plus fort)\n".format(cost, rate(ref), ref.name, ref.atk, ref.pv))
        }
        out.append("\n")
        for (m in mythics.sortedWith(compareBy({ it.cost }, { it.name }))) {
            out.append("coût %d  %5.1f %%  %-44s %2d/%2d  %s\n".format(m.cost, rate(m), m.name, m.atk, m.pv, m.ability))
        }
        val file = File(System.getProperty("user.dir"), "build/reports/mythic-power.txt")
        file.parentFile.mkdirs(); file.writeText(out.toString()); println(out)
        assertTrue(file.length() > 0)
    }
}
