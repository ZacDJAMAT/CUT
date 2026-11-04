package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.ui.components.battle.RoomUi

/** Tout ce qu'il faut pour présenter un tour résolu : récapitulatif écrit et images du rejeu. Pur, calculable hors thread principal. */
internal class PreparedTurn(val outcome: BattleTurnRunner.TurnOutcome.Done, val recap: TurnRecap, val frames: List<ReplayFrame>)

internal object BattleTurnPresenter {
    /** [motion] faux : pas de rejeu (réglage « réduire les animations »), l'état final s'affiche directement. */
    fun prepare(done: BattleTurnRunner.TurnOutcome.Done, config: BattleConfig, motion: Boolean): PreparedTurn {
        val after = toUiState(done.state, TurnPlan.EMPTY, config, done.log)
        // Les salles sont nommées comme le joueur les connaissait pendant ce tour (une salle révélée ensuite reste « mystère »)
        val labels: List<String> = roomsUi(done.before, config).map(RoomUi::name)
        val standings = after.rooms.map { RoomStanding(it.myPv, it.theirPv) }
        val recap = TurnRecapBuilder.build(done.before.turn, done.events, done.names, labels, standings, config)
        val frames = if (motion) TurnReplayBuilder.build(done.before, done.state, done.events, done.names, config) else emptyList()
        return PreparedTurn(done, recap, frames)
    }
}
