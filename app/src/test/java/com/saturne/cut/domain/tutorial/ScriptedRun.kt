package com.saturne.cut.domain.tutorial

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.engine.EventSink
import com.saturne.cut.domain.battle.engine.NoOpSink
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.sim.GameRunner
import kotlin.random.Random

/**
 * Joueur scripté de test : rend le plan du tutoriel au jour courant et note ce qu'il voit en ouvrant chaque jour.
 * Une carte du script absente de la main rend un plan vide et marque la partie comme ratée ([missing]).
 */
internal class ScriptedAi : BattleAi {
    var missing: Int? = null
        private set

    /** Vue du joueur à l'ouverture de chaque jour (index 0 = jour 1). */
    val views: MutableList<PlayerView> = ArrayList()

    override fun plan(view: PlayerView, random: Random): TurnPlan {
        views += view
        val plan = TutorialMatch.planFor(view.turn)
        val inHand = view.hand.map { it.instanceId }.toSet()
        if (plan.placements.any { it.instanceId !in inHand }) {
            if (missing == null) missing = view.turn
            return TurnPlan.EMPTY
        }
        return plan
    }
}

/** Partie du tutoriel jouée hors écran, avec ce que le joueur a vu jour après jour. */
internal class ScriptedRun(val final: BattleState, val ai: ScriptedAi) {
    val won: Boolean get() = (final.outcome as? GameOutcome.Win)?.winner == Side.A

    /** Film [id] du joueur vivant au début du jour [turn] (posé avant), dans la salle [room]. */
    fun aliveAtStart(turn: Int, room: Int, id: Int): Boolean =
        ai.views.getOrNull(turn - 1)?.rooms?.get(room)?.mine?.any { it.card.instanceId == id && !it.flopped } == true

    fun aliveAtEnd(room: Int, id: Int): Boolean =
        final.rooms[room].seatsA.any { it.card.instanceId == id && !it.flopped }

    companion object {
        fun play(seed: Long, sink: EventSink = NoOpSink): ScriptedRun {
            val ai = ScriptedAi()
            val final = GameRunner.play(
                TutorialMatch.playerDeck.cards, TutorialMatch.opponentDeck.cards, ai, GreedyAi(), TutorialMatch.config, seed, sink,
            )
            return ScriptedRun(final, ai)
        }

        /** Le mélange du camp A seul (premier tirage du moteur) : filtre rapide avant de jouer la partie. */
        fun handsFit(seed: Long): Boolean {
            val order = List(TutorialMatch.playerDeck.cards.size) { it }.shuffled(Random(seed))
            val hand = TutorialMatch.config.startingHandSize
            return TutorialMatch.placements.withIndex().all { (i, day) ->
                val known = order.take(hand + i + 1)
                day.all { it.instanceId in known }
            }
        }
    }
}

/** Le scénario attendu : toutes les cartes à temps, saga et casting visibles, victoire du joueur. */
internal fun ScriptedRun.isGood(): Boolean {
    if (ai.missing != null || !won) return false
    val m = TutorialMatch
    // La saga Batman et le casting de Schumacher s'activent au jour 3 : Batman & Robin doit être encore debout
    if (!aliveAtStart(3, m.ROOM_IMAX, m.BATMAN_ROBIN)) return false
    // Le jour de Clooney, Batman & Robin porte encore l'étoile du lien de casting
    if (!aliveAtStart(4, m.ROOM_IMAX, m.BATMAN_ROBIN)) return false
    // Saga Independence Day dans la Rétrospective au jour 5
    if (!aliveAtStart(5, m.ROOM_RETROSPECTIVE, m.INDEPENDENCE_DAY)) return false
    return final.rooms[m.ROOM_BIG_SCREEN].seatsA.any { it.card.instanceId == m.LUMIERE }
}
