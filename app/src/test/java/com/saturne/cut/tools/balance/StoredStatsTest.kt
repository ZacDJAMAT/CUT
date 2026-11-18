package com.saturne.cut.tools.balance

import com.saturne.cut.domain.battle.fixtures.RealCardCatalog
import com.saturne.cut.domain.battle.fixtures.RealCardStats
import com.saturne.cut.domain.battle.stats.CardStatsPool
import com.saturne.cut.domain.battle.stats.FormulaConfig
import com.saturne.cut.domain.model.CardKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * CineClap/03-stats/calcul-stats.md section 7 : les stats stockées dans `cut_database.db` (colonnes `cost`, `atk`, ...)
 * égalent la formule du jeu ([CardStatsPool]), et les cartes des fixtures égalent la base. Si ce test échoue après un
 * changement de [FormulaConfig], relancer `CardStatsExportTest` puis `tools/data_pipeline/apply_card_stats.py`
 * (et incrémenter `statsVersion`). Ignoré proprement si la commande `sqlite3` est absente.
 */
class StoredStatsTest {
    private val formula = FormulaConfig()

    private fun load() = runCatching { BalancePool.loadRows() to BalancePool.loadStoredStats() }.getOrNull()

    @Test fun storedStatsMatchTheFormulaForEveryCard() {
        val loaded = load()
        assumeTrue("base inaccessible (sqlite3 absent ?)", loaded != null)
        val (rows, stored) = loaded!!
        val computed = CardStatsPool.compute(rows.map { it.source }, formula)
        for (row in rows) {
            val id = row.source.dbId
            val s = assertNotNull("carte $id sans stats stockées", stored[id]).let { stored.getValue(id) }
            val c = computed.getValue(id)
            assertEquals("carte $id : version des stats", formula.statsVersion, s.version)
            assertEquals("carte $id : coût", c.cost, s.cost)
            if (row.source.isPerson) {
                assertEquals("carte $id : bonus acteur", c.actorBonus, s.actorBonus)
                assertEquals("carte $id : bonus réalisateur", c.directorBonus, s.directorBonus)
                assertNull("carte $id : ATK d'une personne", s.atk)
                assertNull("carte $id : PV d'une personne", s.pv)
            } else {
                assertEquals("carte $id : ATK", c.atk, s.atk)
                assertEquals("carte $id : PV", c.pv, s.pv)
                assertNull("carte $id : bonus d'un film", s.actorBonus)
                assertEquals("carte $id : part d'ATK", c.share, s.atkShare!!, 1e-4)
            }
        }
    }

    @Test fun mythicCardsHaveNoStoredStatsYet() {
        val loaded = load()
        assumeTrue("base inaccessible (sqlite3 absent ?)", loaded != null)
        val (rows, stored) = loaded!!
        val regular = rows.map { it.source.dbId }.toSet()
        val mythics = stored.filterKeys { it !in regular }.values
        assertEquals(39, mythics.size) // mythiques.md : leurs stats ne sont pas fixées (calcul-stats.md section 6)
        assertTrue(mythics.all { it.cost == null && it.atk == null && it.pv == null && it.version == null })
    }

    @Test fun realCardFixturesEqualTheDatabase() {
        val loaded = load()
        assumeTrue("base inaccessible (sqlite3 absent ?)", loaded != null)
        val stored = loaded!!.second
        for (s in RealCardCatalog.sources) {
            val db = assertNotNull("${s.id} absente de la base", stored[s.dbId]).let { stored.getValue(s.dbId) }
            val fixture = RealCardStats.byId.getValue(s.id)
            assertEquals("${s.id} : coût", db.cost, fixture.cost)
            when (s.kind) {
                CardKind.ACTOR -> assertEquals("${s.id} : bonus", db.actorBonus, fixture.bonus)
                CardKind.DIRECTOR -> assertEquals("${s.id} : bonus", db.directorBonus, fixture.bonus)
                else -> {
                    assertEquals("${s.id} : ATK", db.atk, fixture.atk)
                    assertEquals("${s.id} : PV", db.pv, fixture.pv)
                }
            }
        }
    }

    @Test fun storedShareStaysInsideTheCursorBounds() {
        val loaded = load()
        assumeTrue("base inaccessible (sqlite3 absent ?)", loaded != null)
        val shares = loaded!!.second.values.mapNotNull { it.atkShare }
        assertTrue(shares.isNotEmpty())
        assertTrue(shares.all { it in formula.shareMin - 1e-4..formula.shareMax + 1e-4 })
    }
}
