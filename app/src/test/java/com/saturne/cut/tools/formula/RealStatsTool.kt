package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.fixtures.RealCardSource
import com.saturne.cut.domain.battle.stats.CardSourceRow
import com.saturne.cut.domain.battle.stats.CardStatsPool
import com.saturne.cut.domain.battle.stats.ComputedStats
import com.saturne.cut.domain.battle.stats.FormulaConfig
import java.io.File

/** Calcul des stats des cartes réelles depuis l'export de la base (outil de test, partagé par le générateur et le test). */
internal object RealStatsTool {
    /** Lit `app/build/reports/cards-export.csv`, ou null s'il est absent. */
    fun loadRows(): List<CardSourceRow>? {
        val f = File(Suite.reportsDir(), "cards-export.csv")
        if (!f.exists()) return null
        return Catalog.loadCsv(f).map { CardSourceRow(it.dbId, it.mediaType, it.rarityId, it.notoriety, it.voteAverage, it.voteCount) }
    }

    fun compute(rows: List<CardSourceRow>, config: FormulaConfig = FormulaConfig()): Map<Int, ComputedStats> =
        CardStatsPool.compute(rows, config)

    /** (coût, ATK, PV, bonus) attendus pour une source : acteur -> bonus d'ATK, réalisateur -> bonus de PV. */
    fun expected(source: RealCardSource, stats: ComputedStats): List<Int> = when (source.kind) {
        com.saturne.cut.domain.model.CardKind.ACTOR -> listOf(stats.cost, 0, 0, stats.actorBonus)
        com.saturne.cut.domain.model.CardKind.DIRECTOR -> listOf(stats.cost, 0, 0, stats.directorBonus)
        else -> listOf(stats.cost, stats.atk, stats.pv, 0)
    }
}
