package com.saturne.cut.tools.formula

import com.saturne.cut.domain.battle.fixtures.RealCardSource
import com.saturne.cut.domain.battle.stats.CardSourceRow
import com.saturne.cut.domain.battle.stats.CardStatsPool
import com.saturne.cut.domain.battle.stats.ComputedStats
import com.saturne.cut.domain.battle.stats.FormulaConfig
import com.saturne.cut.tools.balance.BalancePool

/** Calcul des stats des cartes réelles depuis la base embarquée (outil de test, partagé par le générateur et le test). */
internal object RealStatsTool {
    /** Lit la base embarquée (commande `sqlite3`), ou null si elle est inaccessible. */
    fun loadRows(): List<CardSourceRow>? = runCatching { BalancePool.loadRows().map { it.source } }.getOrNull()

    fun compute(rows: List<CardSourceRow>, config: FormulaConfig = FormulaConfig()): Map<Int, ComputedStats> =
        CardStatsPool.compute(rows, config)

    /** (coût, ATK, PV, bonus) attendus pour une source : acteur -> bonus d'ATK, réalisateur -> bonus de PV. */
    fun expected(source: RealCardSource, stats: ComputedStats): List<Int> = when (source.kind) {
        com.saturne.cut.domain.model.CardKind.ACTOR -> listOf(stats.cost, 0, 0, stats.actorBonus)
        com.saturne.cut.domain.model.CardKind.DIRECTOR -> listOf(stats.cost, 0, 0, stats.directorBonus)
        else -> listOf(stats.cost, stats.atk, stats.pv, 0)
    }
}
