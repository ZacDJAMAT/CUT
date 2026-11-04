package com.saturne.cut.ui.screens.battle

import androidx.compose.runtime.Immutable
import com.saturne.cut.ui.components.battle.CardDetailUi
import com.saturne.cut.ui.components.battle.CardFaceUi
import com.saturne.cut.ui.components.battle.RoomArt
import com.saturne.cut.ui.components.battle.RoomUi
import com.saturne.cut.ui.components.battle.TurnAct

/** Deck proposé dans le menu (les decks réels viennent de `RealDecks.all`). */
@Immutable
data class DeckOption(val id: String, val name: String)

/** Image fixe du rejeu d'un tour : le plateau tel qu'il est à cet instant et ce qu'il faut en lire. */
@Immutable
data class ReplayFrame(val rooms: List<RoomUi>, val caption: String, val holdMillis: Long)

/** Position dans le rejeu en cours (affichée sous le plateau avec le bouton « Passer »). */
@Immutable
data class ReplayUi(val index: Int, val count: Int, val caption: String, val holdMillis: Long)

enum class GameResult { VICTORY, DEFEAT, DRAW }

/** Qui a pris la salle à la fin de la partie ; [TIED] = égalité de PV, personne ne la prend. */
enum class RoomResult { MINE, THEIRS, TIED }

@Immutable
data class EndRoomUi(
    val index: Int,
    val name: String,
    val art: RoomArt,
    val result: RoomResult,
    val myPv: Int,
    val theirPv: Int,
    val myAtk: Int,
    val theirAtk: Int,
)

/** Écran de fin de partie. Tout est calculé par le moteur (captures et victoire) ; ici on ne fait que présenter. */
@Immutable
data class EndGameUi(
    val result: GameResult,
    val roomsMine: Int,
    val roomsTheirs: Int,
    val rooms: List<EndRoomUi>,
    val totalPvMine: Int,
    val totalPvTheirs: Int,
    /** Même nombre de salles mais victoire ou défaite : c'est le total des PV qui a tranché. */
    val decidedByPv: Boolean,
) {
    val title: String
        get() = when (result) {
            GameResult.VICTORY -> "VICTOIRE"
            GameResult.DEFEAT -> "DÉFAITE"
            GameResult.DRAW -> "ÉGALITÉ"
        } + " $roomsMine–$roomsTheirs"

    val tiebreakText: String?
        get() = when {
            decidedByPv -> "Autant de salles de chaque côté : le total des PV départage ($totalPvMine contre $totalPvTheirs)."
            result == GameResult.DRAW -> "Même nombre de salles et mêmes PV totaux ($totalPvMine) : égalité parfaite."
            else -> null
        }
}

@Immutable
data class BattleTestUiState(
    val turn: Int = 0,
    val maxTurns: Int = 6,
    val act: TurnAct = TurnAct.PREPARATION,
    /** Dernier jour : les bonus des personnes sont renforcés (annonce à l'écran). */
    val lastDay: Boolean = false,
    val energyLeft: Int = 0,
    val energyTotal: Int = 0,
    val rooms: List<RoomUi> = emptyList(),
    val hand: List<CardFaceUi> = emptyList(),
    val selectedCardId: String? = null,
    /** Titre de la carte sélectionnée (consigne « Touchez une salle pour poser … »). */
    val selectedTitle: String? = null,
    /** Vrai s'il reste de l'énergie ET une carte de la main qu'on pourrait encore payer. */
    val unusedEnergyWarning: Boolean = false,
    /** Partie entamée (au-delà du tour 1 ou avec des poses) : abandonner fait perdre quelque chose. */
    val hasProgress: Boolean = false,
    val pendingCount: Int = 0,
    val errorText: String? = null,
    /** Vrai pendant le calcul et le rejeu du tour : les actions sont bloquées. */
    val isResolving: Boolean = false,
    val replay: ReplayUi? = null,
    /** Non nul : le panneau « ce qui s'est passé » est ouvert. */
    val recap: TurnRecap? = null,
    val endGame: EndGameUi? = null,
    /** Faux après « Voir le plateau » : l'écran de fin est refermé mais la partie reste terminée. */
    val endGameVisible: Boolean = false,
    val detail: CardDetailUi? = null,
    val log: List<String> = emptyList(),
    val seed: Long = 0L,
    val decks: List<DeckOption> = emptyList(),
    val playerDeckId: String = "",
    val opponentDeckId: String = "",
    val playerName: String = "Vous",
    val opponentName: String = "Adversaire",
    val hasRecap: Boolean = false,
    /** Chemins TMDB des affiches des deux decks : l'écran les précharge pour que les cartes n'apparaissent pas vides. */
    val posterPaths: List<String> = emptyList(),
) {
    val isFinished: Boolean get() = endGame != null

    /** Une seule consigne claire, juste au-dessus de la main. */
    val instruction: String
        get() = if (selectedTitle != null) "$selectedTitle : touchez une salle" else "Glissez une carte sur une salle"
}
