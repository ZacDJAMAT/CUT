package com.saturne.cut.domain.battle

import com.saturne.cut.domain.battle.fixtures.RealCardCatalog
import com.saturne.cut.domain.battle.fixtures.RealCardStats
import com.saturne.cut.tools.formula.RealStatsTool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * CineClap/03-stats/calcul-stats.md : les stats stockées des cartes réelles égalent le recalcul depuis l'export de la
 * base (app/build/reports/cards-export.csv). Test ignoré proprement si l'export est absent.
 */
class RealCardStatsTest {
    @Test fun storedStatsMatchRecomputationFromExport() {
        val rows = RealStatsTool.loadRows()
        assumeTrue("export de la base absent", rows != null)
        val stats = RealStatsTool.compute(rows!!)
        val byDb = rows.associateBy { it.dbId }
        for (s in RealCardCatalog.sources) {
            val row = byDb[s.dbId]
            assertNotNull("dbId ${s.dbId} (${s.id}) absent de l'export", row)
            assertEquals("${s.id} : rareté", s.rarity.ordinal + 1, row!!.rarityId)
            assertEquals("${s.id} : type de média", s.kind.isPerson, row.isPerson)
            val e = RealStatsTool.expected(s, stats.getValue(s.dbId))
            val stored = RealCardStats.byId.getValue(s.id)
            assertEquals("${s.id} : coût", e[0], stored.cost)
            assertEquals("${s.id} : ATK", e[1], stored.atk)
            assertEquals("${s.id} : PV", e[2], stored.pv)
            assertEquals("${s.id} : bonus", e[3], stored.bonus)
        }
        assertEquals(RealCardCatalog.sources.map { it.id }.toSet(), RealCardStats.byId.keys)
    }
}
