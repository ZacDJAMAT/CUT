package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.fixtures.RoomInfo
import com.saturne.cut.domain.battle.model.*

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
                is DamageDealt -> "${side(e.attacker)} inflige ${e.amount} à ${n(e.targetInstanceId)} (${room(e.roomIndex)})"
                is CardFlopped -> "Flop : ${n(e.instanceId)} (${room(e.roomIndex)})"
                is RoomCaptured -> "${room(e.roomIndex).replaceFirstChar { it.uppercase() }} : " + when (e.winner) {
                    Side.A -> "à vous (${e.pvA} contre ${e.pvB})"
                    Side.B -> "à l'adversaire (${e.pvB} contre ${e.pvA})"
                    null -> "égalité (${e.pvA})"
                }
                else -> null
            }
        }
    }
}
