package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.model.AbilityFizzled
import com.saturne.cut.domain.battle.model.AbilityTriggered
import com.saturne.cut.domain.battle.model.AuraComputed
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.BonusEnergyGained
import com.saturne.cut.domain.battle.model.CardDrawn
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardRevived
import com.saturne.cut.domain.battle.model.CardStolen
import com.saturne.cut.domain.battle.model.CardsRevealed
import com.saturne.cut.domain.battle.model.CombatSkipped
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.DrawSkipped
import com.saturne.cut.domain.battle.model.EnergySet
import com.saturne.cut.domain.battle.model.GameEnded
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.GlobalBonusChanged
import com.saturne.cut.domain.battle.model.HandRebooted
import com.saturne.cut.domain.battle.model.OpponentCardSeen
import com.saturne.cut.domain.battle.model.RoomCaptured
import com.saturne.cut.domain.battle.model.RoomCaptures
import com.saturne.cut.domain.battle.model.RoomRevealed
import com.saturne.cut.domain.battle.model.RoomState
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.RushesOffered
import com.saturne.cut.domain.battle.model.SeatModified
import com.saturne.cut.domain.battle.model.TokenCreated
import com.saturne.cut.domain.battle.model.TurnStarted

/*
 * Miroir de la partie pour l'invité, qui joue le camp B mais se voit en bas, comme le camp A du solo : les camps sont
 * échangés partout, sans renuméroter les instanceId (rien ne déduit le camp de la plage d'ids). Toutes ces fonctions sont
 * pures et involutives : x.mirrored().mirrored() == x.
 *
 * Le moteur ne résout jamais un état en miroir (il pose A puis B et dépend de l'ordre des camps) : le runner en ligne
 * remet l'état canonique, appelle le moteur, puis remet en miroir l'état et les événements. Seules
 * MoveValidator.validate et BattleEngine.chooseRushes, symétriques, s'appliquent à l'état local en miroir.
 */

/** Camps A et B échangés dans les joueurs, les salles et l'issue. */
fun BattleState.mirrored(): BattleState =
    copy(playerA = playerB, playerB = playerA, rooms = rooms.map { it.mirrored() }, outcome = outcome?.mirrored())

fun RoomState.mirrored(): RoomState = copy(seatsA = seatsB, seatsB = seatsA)

fun GameOutcome.mirrored(): GameOutcome = when (this) {
    is GameOutcome.Win -> GameOutcome.Win(winner.opponent, captures.mirrored())
    is GameOutcome.Draw -> GameOutcome.Draw(captures.mirrored())
}

fun RoomCaptures.mirrored(): RoomCaptures =
    RoomCaptures(byRoom.map { it?.opponent }, totalPvA = totalPvB, totalPvB = totalPvA)

/** Le même événement vu de l'autre camp ; ceux qui ne nomment aucun camp sont rendus tels quels. */
fun BattleEvent.mirrored(): BattleEvent = when (this) {
    is TurnStarted, is RoomRevealed, is CardsRevealed, is CombatSkipped -> this
    is EnergySet -> copy(side = side.opponent)
    is CardDrawn -> copy(side = side.opponent)
    is DrawSkipped -> copy(side = side.opponent)
    is CardPlaced -> copy(side = side.opponent)
    is RoomTriggered -> copy(side = side?.opponent)
    is AuraComputed -> copy(side = side.opponent)
    is DamageDealt -> copy(attacker = attacker.opponent)
    is CardFlopped -> copy(side = side.opponent)
    is AbilityTriggered -> copy(side = side.opponent)
    is SeatModified -> copy(side = side.opponent)
    is CardMoved -> copy(side = side.opponent)
    is AbilityFizzled -> copy(side = side.opponent)
    is CardRemoved -> copy(side = side.opponent)
    is CardRevived -> copy(side = side.opponent)
    is HandRebooted -> copy(side = side.opponent)
    is CardStolen -> copy(from = from.opponent)
    is RushesOffered -> copy(side = side.opponent)
    is TokenCreated -> copy(side = side.opponent)
    is GlobalBonusChanged -> copy(side = side.opponent)
    is BonusEnergyGained -> copy(side = side.opponent)
    is OpponentCardSeen -> copy(viewer = viewer.opponent)
    is RoomCaptured -> copy(
        winner = winner?.opponent, pvA = pvB, pvB = pvA, bonusPvA = bonusPvB, bonusPvB = bonusPvA, atkA = atkB, atkB = atkA,
    )
    is GameEnded -> GameEnded(outcome.mirrored())
}
