package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.engine.DamageDistributor
import com.saturne.cut.domain.battle.model.BattleConfig

/**
 * Textes du tutoriel qui citent des règles PROVISOIRES (nombre de tours, révélation des salles, énergie, actes).
 * Tout vient de [BattleConfig] : si la règle change, le tutoriel suit. PUR (aucun import Android).
 */
class TutorialText(private val config: BattleConfig) {
    private fun list(values: List<Int>): String = when (values.size) {
        0 -> ""
        1 -> values[0].toString()
        else -> values.dropLast(1).joinToString(", ") + " et " + values.last()
    }

    val turns: String get() = "${config.turns} tours"
    val lastTurn: Int get() = config.turns
    val roomCount: Int get() = config.roomCount
    val seats: Int get() = config.seatsPerSide

    /** Salles à gagner : la majorité. */
    val roomsToWin: Int get() = config.roomCount / 2 + 1

    /** « révélées aux tours 1, 2 et 3 » */
    val revealSentence: String
        get() = "révélées aux tours " + list(config.roomRevealTurns.toList())

    val energySentence: String
        get() {
            val perTurn = config.energyByTurn.toList()
            val isTurnNumber = perTurn == (1..config.turns).toList()
            return if (isTurnNumber) "Votre énergie est égale au numéro du tour."
            else "Votre énergie par tour : " + perTurn.joinToString(", ") + "."
        }

    val actsSentences: List<String>
        get() {
            val prep = config.combatStartTurn - 1
            val last = config.turns
            return listOf(
                if (prep <= 1) "Tour 1 : préparation, il n'y a pas de combat." else "Tours 1 à $prep : préparation, il n'y a pas de combat.",
                if (config.combatStartTurn >= last - 1) "Tour ${config.combatStartTurn} : les combats."
                else "Tours ${config.combatStartTurn} à ${last - 1} : les combats.",
                "Tour $last : le dernier jour. Les bonus des personnes sont renforcés.",
            )
        }

    /** Exemple chiffré calculé par le moteur lui-même : « 7 ATK sur 3 cibles : 3, 2 et 2 ». */
    fun atkExample(totalAtk: Int = 7, targets: Int = 3): String {
        val out = IntArray(targets)
        DamageDistributor.distribute(totalAtk, targets, out)
        return "$totalAtk ATK sur $targets cibles : ${list(out.toList())}."
    }

    val crownHint: String
        get() = "Le grand hexagone sous chaque salle = vos PV totaux ; la couronne = qui mène pour l'instant " +
            "(rien n'est décidé avant la fin du tour $lastTurn)."
}
