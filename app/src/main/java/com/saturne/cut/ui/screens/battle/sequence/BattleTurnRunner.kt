package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.PlayerView
import com.saturne.cut.domain.battle.ai.TravelMoves
import com.saturne.cut.domain.battle.ai.takeRushes
import com.saturne.cut.domain.battle.engine.BattleEngine
import com.saturne.cut.domain.battle.engine.ListSink
import com.saturne.cut.domain.battle.engine.PlanError
import com.saturne.cut.domain.battle.engine.TurnResolution
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleEvent
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.battle.model.TurnPhase
import com.saturne.cut.domain.battle.model.TurnPlan
import com.saturne.cut.domain.battle.model.TurnStarted
import com.saturne.cut.ui.screens.battle.BattleLogFormatter
import com.saturne.cut.ui.screens.battle.displayName
import kotlin.random.Random

/** Logique pure (sans coroutines) du ViewModel : démarrage de partie et résolution d'un tour. Testable en JVM. */
internal object BattleTurnRunner {
    /** [opening] : la donne de départ, avant la pioche et l'énergie du tour 1 (affichée jusqu'à l'annonce du tour). */
    class Started(val state: BattleState, val log: List<String>, val opening: BattleState, val events: List<BattleEvent>)

    sealed interface TurnOutcome {
        /**
         * [events] : tous les événements du tour, résolution PUIS ouverture du tour suivant (séparés par [TurnStarted]).
         * [before] : l'état avant la résolution, point de départ du rejeu.
         * [beforeTurnStart] : l'état après la résolution, avant la pioche et l'énergie du tour suivant.
         */
        data class Done(
            val before: BattleState,
            val state: BattleState,
            val log: List<String>,
            val events: List<BattleEvent>,
            val names: Map<Int, String>,
            val beforeTurnStart: BattleState,
        ) : TurnOutcome
        /** [message] : null quand il n'y a rien à afficher (manque d'énergie). */
        data class Failed(val message: String?) : TurnOutcome
    }

    /** [ai] joue le camp B : elle fait ses choix dès l'ouverture d'un tour. */
    fun start(
        deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, seed: Long,
        ai: BattleAi = GreedyAi(), aiRandom: Random = Random(seed * 31 + 2),
    ): Started {
        val sink = ListSink()
        // Le sink reçoit aussi la pioche de départ : le journal du tour 1 nomme toutes les cartes de la main
        val opening = BattleEngine.newGame(deckA, deckB, config, Random(seed), sink)
        val state = ai.takeRushes(BattleEngine.beginTurn(opening, config, sink), Side.B, config, aiRandom, sink)
        return Started(state, BattleLogFormatter.format(sink.events, namesOf(state)), opening, sink.events.dropWhile { it !is TurnStarted })
    }

    /** Plan de l'IA, résolution, puis ouverture du tour suivant si la partie continue. À appeler hors thread principal. */
    fun resolve(
        before: BattleState, planA: TurnPlan, ai: BattleAi, aiRandom: Random, config: BattleConfig,
        /** Outil de test : énergie que l'IA s'autorise quand le joueur a une énergie illimitée. */
        aiEnergyCap: Int = Int.MAX_VALUE,
        /** Coup que l'IA a déjà préparé à l'ouverture du tour ; null : elle le calcule ici. */
        prepared: TurnPlan? = null,
    ): TurnOutcome {
        val view = PlayerView.of(before, Side.B, config)
        val chosen = prepared ?: ai.plan(view.copy(energy = minOf(view.energy, aiEnergyCap)), aiRandom)
        val planB = if (ai.handlesMoves) chosen else TravelMoves.addTo(chosen, before, Side.B, config)
        val sink = ListSink()
        return when (val r = BattleEngine.resolveTurn(before, planA, planB, config, sink)) {
            is TurnResolution.Rejected -> TurnOutcome.Failed(describe(r.error))
            is TurnResolution.Resolved -> {
                val after = if (r.state.phase == TurnPhase.FINISHED) r.state
                else ai.takeRushes(BattleEngine.beginTurn(r.state, config, sink), Side.B, config, aiRandom, sink)
                val names = namesOf(before, after)
                TurnOutcome.Done(before, after, BattleLogFormatter.format(sink.events, names), sink.events.toList(), names, r.state)
            }
        }
    }

    /**
     * Titres réels de TOUTES les cartes connues (pioches, mains, sièges) : le journal du tour 1 ne montre plus
     * « Carte 12 ». Les cartes de la pioche adverse ne sont jamais écrites dans le journal.
     */
    fun namesOf(vararg states: BattleState): Map<Int, String> {
        val names = HashMap<Int, String>()
        // Cassettes retrouvées adverses cachées dans l'un des états : leur nom ne s'écrit jamais dans le journal
        val hidden = HashSet<Int>()
        for (s in states) {
            for (p in listOf(s.playerA, s.playerB)) (p.deck + p.hand).forEach { names[it.instanceId] = displayName(it.def) }
            s.rooms.forEach { room ->
                (room.seatsA + room.seatsB).forEach { names[it.card.instanceId] = displayName(it.card.def) }
                room.seatsB.filter { PlayerView.isHiddenFor(s, it) }.forEach { hidden += it.card.instanceId }
            }
            // La carte posée ce tour est encore dans la main adverse de l'état d'avant
            s.playerB.hand.filter { it.def.let { d -> d is FilmDef && d.ability == MythicAbility.CASSETTE_RETROUVEE } }
                .filter { s.outcome == null && s.turn <= PlayerView.CASSETTE_HIDDEN_UNTIL_TURN }.forEach { hidden += it.instanceId }
        }
        hidden.forEach { names[it] = "une carte cachée" }
        return names
    }

    /** Message affiché pour un refus, ou null : un manque d'énergie ne produit aucun message, la carte ne se pose simplement pas. */
    fun describe(error: PlanError): String? = when (error) {
        is PlanError.NotEnoughEnergy -> null
        // Refus silencieux : la salle ne s'éclaire pas, cela suffit
        is PlanError.CardNotAllowed -> null
        is PlanError.MoveNotAllowed -> null
        is PlanError.RoomFull -> "Salle pleine"
        is PlanError.CardNotInHand -> "Carte indisponible"
        is PlanError.DuplicateCard -> "Déjà posée"
        is PlanError.InvalidRoom -> "Salle invalide"
        is PlanError.RoomLocked -> "Salle fermée (Psychose)"
    }
}
