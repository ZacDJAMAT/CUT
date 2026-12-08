package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.CaptureResolver
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.RoomRules
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.RoomCaptured
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import kotlin.math.exp
import kotlin.math.tanh

/** Paramètres de l'estimation d'un plateau (CineClap/05-architecture/plan-ia.md, lot 2). */
data class RolloutConfig(
    /** Incertitude de base sur l'issue d'une salle, en points de l'écart. */
    val baseUncertainty: Double = 8.0,
    /**
     * Incertitude ajoutée par point d'énergie encore à jouer et par siège libre de la salle (les deux camps). Une valeur
     * plus forte (0,8) gagnait environ 1,4 point de plus en simulation, mais effaçait l'avantage d'une salle déjà tenue :
     * l'IA l'abandonnait pour entasser ses cartes ailleurs.
     */
    val uncertaintyPerEnergySeat: Double = 0.3,
)

/**
 * Estime la probabilité de gagner depuis un plateau : le moteur joue les tours restants sans nouvelle pose, puis capture les
 * salles. Les règles de salle et de mythique comptent donc sans être recopiées ici. Les poses à venir, des deux camps, ne
 * sont couvertes que par l'incertitude.
 */
class RolloutEvaluator(private val settings: RolloutConfig = RolloutConfig()) {
    /** Écart de score de chaque salle, vu de [side] : PV restants, ou ATK en Box-office, comme à la capture. */
    internal fun margins(state: BattleState, side: Side, config: BattleConfig): DoubleArray {
        val out = DoubleArray(state.rooms.size)
        val sink = EventSink { e ->
            if (e is RoomCaptured) {
                val a = if (e.byAtk) e.atkA else e.pvA
                val b = if (e.byAtk) e.atkB else e.pvB
                out[e.roomIndex] = (if (side == Side.A) a - b else b - a).toDouble()
            }
        }
        CaptureResolver.capture(state, config, sink)
        return out
    }

    /** La partie menée à son terme depuis [state] (tour résolu), sans que personne ne pose de carte. */
    internal fun playOut(state: BattleState, config: BattleConfig): BattleState {
        var current = state
        while (current.phase != TurnPhase.FINISHED) {
            val opened = BattleEngine.beginTurn(current, config)
            current = (BattleEngine.resolveTurn(opened, TurnPlan.EMPTY, TurnPlan.EMPTY, config) as TurnResolution.Resolved).state
        }
        return current
    }

    /**
     * [after] : plateau juste après la résolution du tour [after].turn. [opponentPlayed] : les poses adverses de ce tour y
     * sont déjà (imaginées).
     */
    fun evaluate(after: BattleState, side: Side, config: BattleConfig, opponentPlayed: Boolean = false): Double {
        val margins = margins(playOut(after, config), side, config)
        // Tant que ses poses n'y sont pas, le tour en cours reste à jouer : l'adversaire joue en même temps
        var futureEnergy = 0
        for (turn in after.turn + (if (opponentPlayed) 1 else 0)..config.turns) futureEnergy += config.energyAt(turn)
        val p = DoubleArray(margins.size)
        var tiebreak = 0.0
        for ((k, room) in after.rooms.withIndex()) {
            val seats = RoomRules.seatCount(room.activeEffect, config)
            val free = (seats - room.seatsA.size).coerceAtLeast(0) + (seats - room.seatsB.size).coerceAtLeast(0)
            val sigma = settings.baseUncertainty + settings.uncertaintyPerEnergySeat * futureEnergy * free
            p[k] = 1.0 / (1.0 + exp(-LOGISTIC_SCALE * margins[k] / sigma))
            tiebreak += tanh(margins[k] / TIEBREAK_SCALE)
        }
        val majority = if (p.size == 3) p[0] * p[1] + p[0] * p[2] + p[1] * p[2] - 2 * p[0] * p[1] * p[2] else p.average()
        return majority + TIEBREAK_WEIGHT * tiebreak
    }

    private companion object {
        const val LOGISTIC_SCALE = 1.7
        const val TIEBREAK_SCALE = 50.0
        const val TIEBREAK_WEIGHT = 1e-3
    }
}
