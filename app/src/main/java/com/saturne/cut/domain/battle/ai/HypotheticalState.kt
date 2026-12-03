package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.PlayerState
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase

/**
 * Partie reconstituée depuis ce que le joueur sait, pour essayer des coups avec le moteur : adversaire sans main ni pioche,
 * pioche du joueur dans un ordre arbitraire, salles cachées sans effet.
 */
internal fun PlayerView.hypotheticalState(): BattleState {
    val states = rooms.map { r ->
        RoomState(r.index, r.effect, r.revealed, emptyList(), emptyList())
            .withSeats(side, r.mine)
            .withSeats(side.opponent, r.theirs)
    }
    val me = PlayerState(ownDeck, hand, energy, globalAtkBonus = globalAtkMine, globalPvBonus = globalPvMine)
    val them = PlayerState(emptyList(), emptyList(), 0, globalAtkBonus = globalAtkTheirs, globalPvBonus = globalPvTheirs)
    return BattleState(turn, TurnPhase.PLANNING, if (side == Side.A) me else them, if (side == Side.A) them else me, states, null)
}
