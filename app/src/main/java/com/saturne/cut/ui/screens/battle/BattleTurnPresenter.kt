package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.BattleConfig

/** Tout ce qu'il faut pour présenter un tour résolu : le résultat du moteur et les images du déroulé. Pur, calculable hors thread principal. */
internal class PreparedTurn(val outcome: BattleTurnRunner.TurnOutcome.Done, val frames: List<CombatFrame>)

internal object BattleTurnPresenter {
    /** [motion] faux : pas de déroulé (réglage « réduire les animations »), l'état final s'affiche directement. */
    fun prepare(done: BattleTurnRunner.TurnOutcome.Done, config: BattleConfig, motion: Boolean): PreparedTurn {
        val frames = if (motion) CombatSequenceBuilder.build(done.before, done.events, config) else emptyList()
        return PreparedTurn(done, frames)
    }
}
