package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.catalog.RoomInfo
import com.saturne.cut.domain.battle.model.AbilityFizzled
import com.saturne.cut.domain.battle.model.AbilityTriggered
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BonusEnergyGained
import com.saturne.cut.domain.battle.model.CardDrawn
import com.saturne.cut.domain.battle.model.CardFlopped
import com.saturne.cut.domain.battle.model.CardMoved
import com.saturne.cut.domain.battle.model.CardPlaced
import com.saturne.cut.domain.battle.model.CardRemoved
import com.saturne.cut.domain.battle.model.CardRevived
import com.saturne.cut.domain.battle.model.CardStolen
import com.saturne.cut.domain.battle.model.DamageDealt
import com.saturne.cut.domain.battle.model.GlobalBonusChanged
import com.saturne.cut.domain.battle.model.HandRebooted
import com.saturne.cut.domain.battle.model.OpponentCardSeen
import com.saturne.cut.domain.battle.model.RoomCaptured
import com.saturne.cut.domain.battle.model.RoomRevealed
import com.saturne.cut.domain.battle.model.RoomTriggered
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TokenCreated
import com.saturne.cut.domain.battle.model.TurnStarted

/**
 * Met en texte court les événements d'un tour (journal complet du menu). Pur : les noms viennent de [names]
 * (instanceId vers titre réel). Les pioches adverses ne sont jamais écrites (information cachée).
 */
internal object BattleLogFormatter {
    fun format(events: List<BattleEvent>, names: Map<Int, String>): List<String> {
        fun n(id: Int) = names[id] ?: "une carte"
        fun side(s: Side) = if (s == Side.A) "Vous" else "Adversaire"
        fun room(i: Int) = "salle ${i + 1}"
        return events.mapNotNull { e ->
            when (e) {
                is TurnStarted -> "Tour ${e.turn}"
                is CardDrawn -> if (e.side == Side.A) "Vous piochez ${n(e.instanceId)}" else null
                is RoomRevealed -> "${room(e.roomIndex).replaceFirstChar { it.uppercase() }} révélée : ${RoomInfo.of(e.effect).cinemaName}"
                is CardPlaced -> "${side(e.side)} : ${n(e.instanceId)} en ${room(e.roomIndex)}"
                is RoomTriggered -> "${room(e.roomIndex).replaceFirstChar { it.uppercase() }} : ${RoomInfo.of(e.effect).cinemaName} se déclenche" +
                    when (e.side) {
                        Side.A -> " pour vous"
                        Side.B -> " pour l'adversaire"
                        null -> ""
                    }
                is CardRemoved -> "${n(e.instanceId)} quitte la ${room(e.roomIndex)}"
                is CardRevived -> "${n(e.instanceId)} revient en ${room(e.roomIndex)}"
                is HandRebooted -> if (e.side == Side.A) "Vous remettez votre main dans le deck" else "L'adversaire remet sa main dans son deck"
                is CardStolen -> if (e.from == Side.A) "L'adversaire vous prend ${n(e.instanceId)}" else "Vous prenez ${n(e.instanceId)}"
                is DamageDealt -> if (e.source == DamageDealt.ROOM_SOURCE) "${n(e.targetInstanceId)} perd ${e.amount} PV (${room(e.roomIndex)})"
                else "${side(e.attacker)} inflige ${e.amount} à ${n(e.targetInstanceId)} (${room(e.roomIndex)})"
                is CardFlopped -> "Flop : ${n(e.instanceId)} (${room(e.roomIndex)})"
                is AbilityTriggered -> "${side(e.side)} : ${n(e.instanceId)}, ${e.ability.label}"
                is CardMoved -> "${n(e.instanceId)} passe de la ${room(e.fromRoom)} à la ${room(e.toRoom)}"
                is AbilityFizzled -> "${n(e.targetInstanceId)} reste en ${room(e.roomIndex)} : aucun siège libre"
                is TokenCreated -> "${side(e.side)} : jeton ${e.card.def.name} en ${room(e.roomIndex)}"
                is GlobalBonusChanged -> "${side(e.side)} : tous les films ont +${e.atk} ATK et +${e.pv} PV"
                is BonusEnergyGained -> if (e.side == Side.A) "Vous gagnez +${e.amount} énergie au tour suivant" else null
                // Information cachée : seul le joueur voit la carte révélée par Premiers mots
                is OpponentCardSeen -> if (e.viewer == Side.A) "Vous voyez ${n(e.instanceId)} dans la main adverse" else null
                is RoomCaptured -> "${room(e.roomIndex).replaceFirstChar { it.uppercase() }} : " + run {
                    val mine = if (e.byAtk) "${e.atkA} ATK" else "${e.pvA}"
                    val theirs = if (e.byAtk) "${e.atkB} ATK" else "${e.pvB}"
                    when (e.winner) {
                        Side.A -> "à vous ($mine contre $theirs)"
                        Side.B -> "à l'adversaire ($theirs contre $mine)"
                        null -> "égalité ($mine)"
                    }
                }
                else -> null
            }
        }
    }
}
