package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.engine.MoveValidator
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.BattleState
import com.saturne.cut.domain.battle.model.CardInstance
import com.saturne.cut.domain.battle.model.FilmDef
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.MythicValues
import com.saturne.cut.domain.battle.model.RoomEffect
import com.saturne.cut.domain.battle.model.SeatedCard
import com.saturne.cut.domain.battle.model.Side
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity

/**
 * Vue d'une salle pour un joueur. [effect] vaut NEUTRAL tant que la salle n'est pas révélée.
 * [locked] : une Psychose y est en jeu et interdit toute pose, aux deux camps (Porte fermée).
 */
data class RoomView(
    val index: Int,
    val revealed: Boolean,
    val effect: RoomEffect,
    val mine: List<SeatedCard>,
    val theirs: List<SeatedCard>,
    val locked: Boolean = false,
)

/**
 * Ce qu'un joueur a le droit de savoir : sa main et son énergie, les cartes restant dans sa pioche (sans l'ordre),
 * le plateau (public), les effets des salles révélées et le nombre de cartes de l'adversaire. Ni la main ni le deck adverses, sauf la carte révélée par Premiers mots
 * ou la main entière en Fuite de Scénario ([knownOpponentCards]).
 * Les Blair Witch adverses sont masquées jusqu'à la fin du tour 5 (Cassette retrouvée).
 */
data class PlayerView(
    val side: Side,
    val turn: Int,
    val energy: Int,
    val hand: List<CardInstance>,
    val rooms: List<RoomView>,
    val config: BattleConfig,
    val globalAtkMine: Int = 0,
    val globalAtkTheirs: Int = 0,
    val knownOpponentCards: List<CardInstance> = emptyList(),
    val globalPvMine: Int = 0,
    val globalPvTheirs: Int = 0,
    /** Cartes restantes de sa propre pioche, **sans leur ordre** : rangées par identifiant. */
    val ownDeck: List<CardInstance> = emptyList(),
    /** Rushes : cartes proposées à ce joueur, en attente de son choix. */
    val rushes: List<CardInstance> = emptyList(),
    /** Informations publiques sur l'adversaire. */
    val opponentHandSize: Int = 0,
    val opponentDeckSize: Int = 0,
) {
    companion object {
        /** Dernier tour où une Cassette retrouvée reste cachée. */
        const val CASSETTE_HIDDEN_UNTIL_TURN = MythicValues.CASSETTE_HIDDEN_UNTIL_TURN
        private const val HIDDEN_ATK_PER_COST = 4
        private const val HIDDEN_PV_PER_COST = 5

        /** Estimation moyenne d'une carte cachée, d'après son coût seul. */
        fun hiddenDef(cost: Int) = FilmDef(
            "hidden", "Carte cachée", CardRarity.COMMON, cost, CardKind.MOVIE,
            HIDDEN_ATK_PER_COST * cost, HIDDEN_PV_PER_COST * cost,
        )

        /** Vrai si [seat] adverse est une Cassette retrouvée encore cachée à ce stade de la partie. */
        fun isHiddenFor(state: BattleState, seat: SeatedCard): Boolean =
            state.outcome == null && isCassetteHidden(state.turn, seat)

        /** Vrai si [seat] est une Cassette retrouvée dont l'identité reste cachée au tour [turn]. */
        fun isCassetteHidden(turn: Int, seat: SeatedCard): Boolean =
            turn <= CASSETTE_HIDDEN_UNTIL_TURN && (seat.card.def as? FilmDef)?.ability == MythicAbility.CASSETTE_RETROUVEE

        fun of(state: BattleState, side: Side, config: BattleConfig): PlayerView {
            val opponent = state.player(side.opponent)
            val seen = state.player(side).seenOpponentCard
            return PlayerView(
                side = side,
                turn = state.turn,
                energy = state.player(side).energy,
                hand = state.player(side).hand,
                rooms = state.rooms.map {
                    val theirs = it.seats(side.opponent).map { s ->
                        if (isHiddenFor(state, s)) s.copy(card = CardInstance(s.card.instanceId, hiddenDef(s.card.def.cost))) else s
                    }
                    RoomView(it.index, it.revealed, it.activeEffect, it.seats(side), theirs, MoveValidator.isRoomLocked(state, it.index))
                },
                config = config,
                globalAtkMine = state.player(side).globalAtkBonus,
                globalAtkTheirs = opponent.globalAtkBonus,
                globalPvMine = state.player(side).globalPvBonus,
                globalPvTheirs = opponent.globalPvBonus,
                // Fuite de Scénario : toute la main adverse ; sinon la seule carte vue par Premiers mots
                knownOpponentCards = if (state.handsExposed) opponent.hand
                else listOfNotNull(seen?.let { id -> opponent.hand.firstOrNull { it.instanceId == id } }),
                ownDeck = state.player(side).deck.sortedBy { it.instanceId },
                rushes = state.player(side).rushes,
                opponentHandSize = opponent.hand.size,
                opponentDeckSize = opponent.deck.size,
            )
        }
    }
}
