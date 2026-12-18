package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.NoOpSink
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import kotlin.random.Random

/**
 * Partie en ligne en lockstep : chaque appareil calcule la même partie à partir de la graine commune, des deux decks et
 * des coups échangés. Travaille toujours sur l'état canonique (camp A = hôte), jamais sur un état en miroir.
 * À la différence du solo, personne ne choisit ses Rushes à l'ouverture du tour : les choix voyagent dans les coups.
 */
object LockstepResolver {
    /** [opening] : la donne de départ, avant la pioche du tour 1 ; [state] : le tour 1 ouvert. */
    data class Started(val opening: BattleState, val state: BattleState)

    sealed interface Step {
        /**
         * [ready] : l'état ouvert, choix des Rushes appliqués (point de départ du déroulé du tour) ; [beforeTurnStart] :
         * après la résolution, avant l'ouverture du tour suivant ; [state] : le tour suivant ouvert, ou la partie finie.
         */
        data class Resolved(val ready: BattleState, val beforeTurnStart: BattleState, val state: BattleState) : Step

        /** Coup refusé par le moteur ([side] fautif), ou erreur pendant la résolution ([side] null) : la partie s'arrête. */
        data class Invalid(val side: Side?) : Step
    }

    sealed interface Replay {
        /** L'état canonique atteint : le tour suivant ouvert, ou la partie finie. */
        data class Reached(val state: BattleState) : Replay
        /** La partie s'est arrêtée sur un coup invalide au tour [turn]. */
        data class Ended(val turn: Int, val side: Side?) : Replay
        /** Au tour [turn], une empreinte reçue ne correspond pas à l'état recalculé. */
        data class Desync(val turn: Int) : Replay
    }

    /** Donne de départ tirée de [seed] et ouverture du tour 1 (sans choix des Rushes). */
    fun start(deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, seed: Long, sink: EventSink = NoOpSink): Started {
        val opening = BattleEngine.newGame(deckA, deckB, config, Random(seed), sink)
        return Started(opening, BattleEngine.beginTurn(opening, config, sink))
    }

    /**
     * Résout le tour ouvert [opened] avec les coups des deux camps : Rushes de A puis de B (l'ordre est sans effet, chacun
     * ne touche que son camp), résolution, puis ouverture du tour suivant si la partie continue. Le coup adverse n'est pas
     * fiable : tout refus ou toute erreur du moteur donne [Step.Invalid], le même des deux côtés.
     */
    fun resolve(opened: BattleState, turnA: OnlineTurn, turnB: OnlineTurn, config: BattleConfig, sink: EventSink = NoOpSink): Step {
        require(opened.phase == TurnPhase.PLANNING) { "tour non ouvert : ${opened.phase}" }
        return try {
            // Le choix d'une carte hors des Rushes proposés est ignoré : le moteur choisit alors d'office, pareil partout
            val ready = pick(pick(opened, Side.A, turnA.rushesPick), Side.B, turnB.rushesPick)
            when (val r = BattleEngine.resolveTurn(ready, turnA.plan, turnB.plan, config, sink)) {
                is TurnResolution.Rejected -> Step.Invalid(r.side)
                is TurnResolution.Resolved -> {
                    val next = if (r.state.phase == TurnPhase.FINISHED) r.state else BattleEngine.beginTurn(r.state, config, sink)
                    Step.Resolved(ready, r.state, next)
                }
            }
        } catch (e: Exception) {
            // Coup malveillant ou cas limite du moteur : jamais de plantage, une fin « coup invalide »
            Step.Invalid(null)
        }
    }

    /**
     * Reprise d'une partie : rejoue depuis la graine tous les coups reçus ([turns] dans l'ordre, du tour 1 au dernier
     * complet) en vérifiant à chaque tour l'empreinte des deux coups.
     */
    fun replay(
        deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, seed: Long, turns: List<Pair<OnlineTurn, OnlineTurn>>,
    ): Replay {
        var state = start(deckA, deckB, config, seed).state
        for ((turnA, turnB) in turns) {
            if (state.phase != TurnPhase.PLANNING) break
            val digest = StateDigest.of(state)
            if (turnA.digest != digest || turnB.digest != digest) return Replay.Desync(state.turn)
            state = when (val step = resolve(state, turnA, turnB, config)) {
                is Step.Resolved -> step.state
                is Step.Invalid -> return Replay.Ended(state.turn, step.side)
            }
        }
        return Replay.Reached(state)
    }

    /** Applique le choix des Rushes de [side], s'il y en a un ; ne produit pas d'événement (l'état prêt l'inclut). */
    private fun pick(state: BattleState, side: Side, instanceId: Int?): BattleState =
        if (instanceId == null) state else BattleEngine.chooseRushes(state, side, instanceId)
}
