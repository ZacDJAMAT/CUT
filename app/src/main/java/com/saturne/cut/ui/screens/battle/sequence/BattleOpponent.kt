package com.saturne.cut.ui.screens.battle.sequence

import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.TurnPlan

/**
 * Coup du joueur local pour un tour : son plan et, s'il avait des Rushes à choisir, la carte gardée (null sinon).
 * En solo, le choix des Rushes est déjà appliqué à l'état au moment du choix : [rushesPick] n'y sert pas.
 */
internal data class LocalTurn(val plan: TurnPlan, val rushesPick: Int? = null)

/**
 * L'adversaire du joueur local (camp B) : l'IA en solo, un autre joueur en ligne. Le ViewModel ne connaît que cette
 * interface ; toutes les règles restent dans le moteur. Appelée depuis le thread principal.
 */
internal interface BattleOpponent {
    /** Faux si « Rejouer », « Nouvelle partie » et le changement de deck n'ont pas de sens (partie en ligne). */
    val allowsRestart: Boolean

    /** Vrai pendant que le joueur a fini son tour et attend le coup de l'adversaire. */
    val isWaiting: Boolean

    /** Démarre une partie : donne de départ et ouverture du tour 1, choix éventuels de l'adversaire compris. */
    fun start(deckA: List<CardDef>, deckB: List<CardDef>, config: BattleConfig, seed: Long): BattleTurnRunner.Started

    /** Un tour vient de s'ouvrir sur [state] (pas encore jouable à l'écran : annonce, effets d'ouverture). */
    fun onTurnOpened(state: BattleState, config: BattleConfig)

    /** Le tour est devenu jouable à l'écran ; appelé à chaque publication tant qu'il l'est. */
    fun onTurnPlayable()

    /** Coup de l'adversaire, résolution du tour [before] et ouverture du suivant. À appeler depuis le thread principal. */
    suspend fun resolve(before: BattleState, mine: LocalTurn, config: BattleConfig): BattleTurnRunner.TurnOutcome

    /** Abandonne tout calcul ou attente en cours (relance, sortie du combat). */
    fun cancel()
}
