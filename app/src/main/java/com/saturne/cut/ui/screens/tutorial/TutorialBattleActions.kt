package com.saturne.cut.ui.screens.tutorial

import com.saturne.cut.domain.tutorial.TutorialAction
import com.saturne.cut.ui.screens.battle.BattleActions
import com.saturne.cut.ui.screens.battle.BattleTestViewModel

/**
 * Actions de l'écran de combat pendant la partie scriptée : seule l'action que le tutoriel attend passe au combat, et
 * le tutoriel n'en est prévenu que si le combat l'a vraiment jouée. Ce qui ferait sortir du script (annuler une pose,
 * nouvelle partie, abandon, changement de deck) n'est pas relié. Le combat lui-même n'est pas modifié : on n'appelle que
 * ses fonctions publiques, sur son instance dédiée au tutoriel.
 *
 * [onAnnounced] reçoit le jour dont l'annonce vient de passer ; [onAdvanceHeld] : un passage d'image a été retenu, à
 * relâcher quand le tutoriel le permettra (« Suite »).
 */
internal class TutorialBattleActions(
    private val battle: BattleTestViewModel,
    private val tutorial: TutorialViewModel,
    private val onAnnounced: (Int) -> Unit,
    private val onAdvanceHeld: () -> Unit,
) {
    val actions: BattleActions = BattleActions(
        onSelectCard = ::select,
        onPlaceInRoom = { room -> battle.uiState.value.selectedCardId?.toIntOrNull()?.let { place(it, room) } },
        onDropCard = { card, room, target -> if (target == null) card.toIntOrNull()?.let { place(it, room) } },
        canPlace = { card, room, target ->
            target == null && card.toIntOrNull()?.let { tutorial.allows(TutorialAction.Place(it, room)) } == true &&
                battle.canPlace(card, room, null)
        },
        onClearError = battle::onClearError,
        onEndTurn = ::endTurn,
        onCombatAdvance = ::advance,
        onTurnAnnounced = {
            onAnnounced(battle.uiState.value.turn)
            battle.onTurnAnnounced()
        },
        onShowDetail = battle::onShowDetail,
        onDismissDetail = battle::onDismissDetail,
        onDismissEndGame = battle::onDismissEndGame,
        onShowEndGame = battle::onShowEndGame,
        // Aucune n'apparaît avec les salles et les decks du tutoriel ; reliées quand même pour ne jamais bloquer une partie
        onChooseStat = battle::onChooseStat,
        onChooseRushes = battle::onChooseRushes,
    )

    /** « Faites-le pour moi » : joue l'action attendue par le même chemin que le joueur. */
    fun perform(action: TutorialAction) {
        when (action) {
            is TutorialAction.Place -> place(action.cardIndex, action.roomIndex)
            TutorialAction.EndTurn -> endTurn()
            is TutorialAction.Select -> select(action.cardIndex.toString())
            TutorialAction.AdvanceFrame -> advance()
        }
    }

    private fun select(cardId: String) {
        val index = cardId.toIntOrNull() ?: return
        if (tutorial.allows(TutorialAction.Select(index))) battle.onSelectCard(cardId)
    }

    private fun place(cardIndex: Int, room: Int) {
        val action = TutorialAction.Place(cardIndex, room)
        if (!tutorial.allows(action)) return
        val before = battle.uiState.value.pendingCount
        battle.onDropCard(cardIndex.toString(), room, null)
        if (battle.uiState.value.pendingCount > before) tutorial.onPerformed(action)
    }

    private fun endTurn() {
        if (!tutorial.allows(TutorialAction.EndTurn)) return
        battle.onEndTurn()
        if (battle.uiState.value.isResolving) tutorial.onPerformed(TutorialAction.EndTurn)
    }

    private fun advance() {
        if (tutorial.allows(TutorialAction.AdvanceFrame)) {
            battle.onCombatAdvance()
            tutorial.onPerformed(TutorialAction.AdvanceFrame)
        } else {
            onAdvanceHeld()
        }
    }
}
