package com.saturne.cut.ui.screens.battle.online

import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.online.MatchStake
import com.saturne.cut.domain.battle.online.Seat

/**
 * Tout ce qu'il faut pour jouer un match en ligne, fourni par le salon une fois la graine fixée. Les decks et les pseudos
 * sont ceux des camps canoniques : A = hôte, B = invité. [seat] : la place du joueur de cet appareil.
 */
data class OnlineBattleSetup(
    val code: String,
    val seat: Seat,
    val seed: Long,
    val deckA: NamedDeck,
    val deckB: NamedDeck,
    val nameA: String,
    val nameB: String,
    /** Compte de l'adversaire, pour le bilan des duels entre amis ; null si inconnu. */
    val opponentUid: String? = null,
    /** Mise du match tel qu'il a commencé (salon public) ; null pour un match entre amis. */
    val stake: MatchStake? = null,
    /** Mon solde juste avant que la mise ne soit payée ; null à la reprise d'un match (le solde réel sert alors). */
    val startBalance: Int? = null,
) {
    val myDeck: NamedDeck get() = if (seat == Seat.HOST) deckA else deckB
    val theirDeck: NamedDeck get() = if (seat == Seat.HOST) deckB else deckA
    val myName: String get() = if (seat == Seat.HOST) nameA else nameB
    val opponentName: String get() = if (seat == Seat.HOST) nameB else nameA
}
