package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.model.MoveCard
import com.saturne.cut.domain.battle.model.PlaceCard
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.domain.battle.model.TurnPlan

/**
 * Tour que le joueur prépare : poses, déplacements (Cinéma Ambulant) et choix « Choisis ton histoire ». Immuable : chaque
 * action en renvoie une copie, que le ViewModel ne garde qu'une fois validée par le moteur.
 */
internal data class TurnDraft(
    val placements: List<PlaceCard> = emptyList(),
    val moves: List<MoveCard> = emptyList(),
    /** Choix des cartes posées qui en demandent un, par instanceId. */
    val choices: Map<Int, StatChoice> = emptyMap(),
    /** Carte posée dont le choix est en attente : le dialogue est ouvert tant qu'elle n'est pas nulle. */
    val choiceFor: Int? = null,
) {
    val isEmpty: Boolean get() = placements.isEmpty() && moves.isEmpty()

    /** Plan affiché et validé pendant la préparation : les choix ne changent pas la légalité d'une pose. */
    fun plan(): TurnPlan = TurnPlan(placements, moves = moves)

    /** Plan envoyé au moteur en fin de tour : les choix des seules cartes encore posées. */
    fun toTurnPlan(): TurnPlan =
        TurnPlan(placements, choices.filterKeys { id -> placements.any { it.instanceId == id } }, moves)

    fun withPlacement(placement: PlaceCard): TurnDraft = copy(placements = placements + placement)

    fun withMove(move: MoveCard): TurnDraft = copy(moves = moves + move)

    /** Répond au choix en attente ; sans choix en attente, rien ne change. */
    fun withChoice(choice: StatChoice): TurnDraft {
        val id = choiceFor ?: return this
        return copy(choices = choices + (id to choice), choiceFor = null)
    }

    /** Retire la pose de [id], et son choix. */
    fun withoutPlacement(id: Int): TurnDraft =
        copy(placements = placements.filterNot { it.instanceId == id }).withoutChoiceOf(id)

    fun withoutLastPlacement(): TurnDraft {
        val last = placements.lastOrNull() ?: return this
        return copy(placements = placements.dropLast(1)).withoutChoiceOf(last.instanceId)
    }

    fun withoutMove(id: Int): TurnDraft = copy(moves = moves.filterNot { it.instanceId == id })

    fun withoutLastMove(): TurnDraft = copy(moves = moves.dropLast(1))

    private fun withoutChoiceOf(id: Int): TurnDraft =
        copy(choices = choices - id, choiceFor = choiceFor.takeIf { it != id })
}
