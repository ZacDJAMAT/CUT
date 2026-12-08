package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.TurnStarted
import com.saturne.cut.ui.screens.battle.CombatFrame

/** Tout ce qu'il faut pour présenter un tour résolu : le résultat du moteur et les images du déroulé. Pur, calculable hors thread principal. */
internal class PreparedTurn(
    val outcome: BattleTurnRunner.TurnOutcome.Done,
    val frames: List<CombatFrame>,
    /** Effets de salle de l'ouverture du tour suivant, joués après son annonce. */
    val opening: List<CombatFrame> = emptyList(),
)

internal object BattleTurnPresenter {
    /** [motion] faux (réglage « réduire les animations ») : pas de déroulé, mais les mythiques sont quand même présentées avant l'état final. */
    fun prepare(done: BattleTurnRunner.TurnOutcome.Done, config: BattleConfig, motion: Boolean): PreparedTurn {
        val all = CombatSequenceBuilder.build(done.before, done.events, config)
        val frames = if (motion) all else all.filter { it.intro != null }
        val opening = if (!motion) emptyList() else CombatSequenceBuilder.buildOpening(
            done.beforeTurnStart, done.state, done.events.dropWhile { it !is TurnStarted }, config,
        )
        return PreparedTurn(done, frames, opening)
    }
}
