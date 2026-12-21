package com.saturne.cut.ui.screens.battle

import com.saturne.cut.ui.components.battle.effects.TravelFlight
import androidx.compose.runtime.Immutable
import com.saturne.cut.ui.components.battle.effects.PiracyUi
import com.saturne.cut.ui.components.battle.mythic.MythicIntroUi
import com.saturne.cut.domain.battle.model.MythicAbility
import com.saturne.cut.domain.battle.model.StatChoice
import com.saturne.cut.ui.components.battle.card.CardDetailUi
import com.saturne.cut.ui.components.battle.card.CardFaceUi
import com.saturne.cut.ui.components.battle.effects.FigurineSpawn
import com.saturne.cut.ui.components.battle.card.MythicDetailUi
import com.saturne.cut.ui.components.battle.board.RoomAttack
import com.saturne.cut.ui.components.battle.board.RoomArt
import com.saturne.cut.ui.components.battle.board.RoomUi
import com.saturne.cut.ui.components.battle.effects.TrickMove
import com.saturne.cut.ui.components.battle.TurnAct
import com.saturne.cut.ui.screens.battle.devtools.RoomTestSetup
import com.saturne.cut.ui.screens.battle.online.OnlineBattleUi

/**
 * Deck proposé dans le menu (les decks réels viennent de `RealDecks.all`). [summary] : totaux ATK et PV des films ;
 * [cards] : une ligne par carte (coût, nom, stats), films puis personnes, par coût croissant.
 */
@Immutable
data class DeckOption(
    val id: String,
    val name: String,
    val description: String = "",
    val summary: String = "",
    val cards: List<String> = emptyList(),
)

/**
 * Animation sur mesure d'une capacité mythique, jouée sur tout l'écran pendant l'image de ses effets. [mine] : la capacité est de votre camp.
 * [room] et [roomCount] : la salle concernée et le nombre de salles, pour les animations qui se jouent sur une salle précise (Temps figé).
 * [trick] : la carte que Trucage ou Raccord invisible déplace (sièges de départ et d'arrivée). [seen] : la carte que Premiers mots révèle, avec son rang
 * ([handIndex] sur [handSize] cartes) dans la main d'où elle sort : la main adverse si [mine], la nôtre sinon.
 */
@Immutable
data class AbilityScene(
    val ability: MythicAbility, val mine: Boolean, val room: Int = 0, val roomCount: Int = 3, val shootMs: Int = 0,
    val trick: TrickMove? = null, val seen: CardFaceUi? = null,
    /** Raccord invisible : siège de La Corde dans sa salle ([room]), d'où part la corde. */
    val originSeat: Int = 0,
    val handIndex: Int = 0, val handSize: Int = 1,
    /** Premiers mots : si la carte vue est mythique, son mythe et sa capacité (null sinon). */
    val mythic: MythicDetailUi? = null,
    /**
     * Produits dérivés : les Figurines créées ([originSeat] : siège de La Guerre des étoiles dans [room]) ; vide si la salle est pleine (repli).
     * Infiltration : les Navets créés dans le camp d'en face ([originSeat] : siège de Parasite dans [room]), jamais vide.
     */
    val spawns: List<FigurineSpawn> = emptyList(),
    /**
     * Cliffhanger : [originSeat] est le siège de la carte dans [room] (grille du haut si elle est adverse, donc `!mine`). [resume] : la scène du tour suivant
     * (l'ATK est multipliée), sinon celle de l'arrivée (l'ATK tombe à 0).
     */
    val resume: Boolean = false,
    /** Choisis ton histoire : le bonus gardé ([originSeat] : siège de la carte dans [room]). */
    val choice: StatChoice = StatChoice.PV,
)

/**
 * Image fixe du déroulé d'un tour : le plateau tel qu'il est à cet instant. [focusRoom] : la salle en train de se battre
 * (null pendant la révélation) ; [attack] : qui attaque à cet instant dans cette salle ; [damage] : total infligé par cette attaque.
 */
@Immutable
data class CombatFrame(
    val rooms: List<RoomUi>,
    val holdMillis: Long,
    val focusRoom: Int? = null,
    val attack: RoomAttack = RoomAttack.NONE,
    val damage: Int = 0,
    /** Mythique présentée à cet instant : l'image attend le toucher du joueur ([holdMillis] ne compte pas) ; null sinon. */
    val intro: MythicIntroUi? = null,
    /**
     * Main à montrer à cet instant quand une capacité fait piocher (les cartes piochées n'y sont qu'à partir de leur image) ;
     * null : la main de l'état affiché. [drawn] : cartes qui viennent d'être piochées, elles arrivent en animation.
     */
    val hand: List<CardFaceUi>? = null,
    val drawn: Set<String> = emptySet(),
    /** Cartes de [hand] qui repartent dans la pioche (Reboot) : la pioche jouée à l'envers, une carte après l'autre. */
    val returning: Set<String> = emptySet(),
    /** Une mythique est révélée à cet instant : l'écran tremble et le téléphone vibre au moment de son embrasement. */
    val ignite: Boolean = false,
    /** Animation sur mesure de la capacité dont cette image montre les effets ; null sinon. */
    val scene: AbilityScene? = null,
    /** Image d'un effet de salle : la salle est mise en avant sans les pastilles de combat. */
    val roomEffect: Boolean = false,
    /** Énergie à montrer à cet instant (disponible et totale) quand une salle en donne ; null : celle de l'état affiché. */
    val energy: Int? = null,
    /** Piratage : les deux cartes qui changent de main à cette image. */
    val piracy: PiracyUi? = null,
    /** Cinéma Ambulant : les cartes qui volent de leur ancien siège au nouveau à cette image. */
    val flights: List<TravelFlight> = emptyList(),
    /** Une légendaire est sacrée à cet instant (sans mythique) : secousse plus douce au claquement. */
    val crown: Boolean = false,
)

/** Image en cours du déroulé : l'écran attend [holdMillis] puis demande la suivante. */
@Immutable
data class CombatUi(
    val index: Int,
    val count: Int,
    val holdMillis: Long,
    val focusRoom: Int? = null,
    val attack: RoomAttack = RoomAttack.NONE,
    val damage: Int = 0,
    val intro: MythicIntroUi? = null,
    val ignite: Boolean = false,
    val scene: AbilityScene? = null,
    val roomEffect: Boolean = false,
    val piracy: PiracyUi? = null,
    val flights: List<TravelFlight> = emptyList(),
    val crown: Boolean = false,
)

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
    /** Affiche vedette : le film ou la série qui a le plus de PV dans la salle (les deux camps confondus). Null si aucun n'a survécu. */
    val star: CardFaceUi? = null,
    /** Camp de [star] : vrai si c'est un de vos films. */
    val starIsMine: Boolean = true,
    /** Box-office : la salle s'est jouée à l'ATK. */
    val scoredByAtk: Boolean = false,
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
    /** En ligne, partie gagnée ou perdue sans aller aux points (abandon, délai, coup invalide) : ce qui s'est passé. */
    val forfeitText: String? = null,
) {
    val title: String
        get() = when (result) {
            GameResult.VICTORY -> "VICTOIRE"
            GameResult.DEFEAT -> "DÉFAITE"
            GameResult.DRAW -> "ÉGALITÉ"
        } + if (forfeitText == null) " $roomsMine–$roomsTheirs" else ""

    val tiebreakText: String?
        get() = forfeitText ?: when {
            decidedByPv -> "Autant de salles de chaque côté : le total des PV départage ($totalPvMine contre $totalPvTheirs)."
            else -> null
        }
}

@Immutable
data class BattleUiState(
    val turn: Int = 0,
    val maxTurns: Int = 6,
    val act: TurnAct = TurnAct.PREPARATION,
    /** Premier tour d'un acte : annonce en bobine qui brûle, sinon ticket de tour. */
    val actStart: Boolean = false,
    /** Dernier jour : les bonus des personnes sont renforcés (annonce à l'écran). */
    val lastDay: Boolean = false,
    val energyLeft: Int = 0,
    val energyTotal: Int = 0,
    val rooms: List<RoomUi> = emptyList(),
    val hand: List<CardFaceUi> = emptyList(),
    /** Cartes de [hand] qui viennent d'être piochées par une capacité : elles arrivent en animation. */
    val drawnIds: Set<String> = emptySet(),
    /** Cartes de la main qui repartent dans la pioche à cet instant (Reboot). */
    val returningIds: Set<String> = emptySet(),
    val selectedCardId: String? = null,
    /** Titre de la carte sélectionnée (consigne « Touchez une salle pour poser … »). */
    val selectedTitle: String? = null,
    /** Partie entamée (au-delà du tour 1 ou avec des poses) : abandonner fait perdre quelque chose. */
    val hasProgress: Boolean = false,
    val pendingCount: Int = 0,
    val errorText: String? = null,
    /** Vrai pendant le calcul et le déroulé du tour : la main reste visible mais les actions sont bloquées. */
    val isResolving: Boolean = false,
    /** L'adversaire réfléchit encore à son coup : le joueur a fini son tour et attend. */
    val opponentThinking: Boolean = false,
    /** Compte les actions de jeu du joueur : chaque changement remet son inactivité à zéro. */
    val plays: Int = 0,
    /** Non nul pendant que les salles se battent une par une. */
    val combat: CombatUi? = null,
    val endGame: EndGameUi? = null,
    /** Faux après « Voir le plateau » : l'écran de fin est refermé mais la partie reste terminée. */
    val endGameVisible: Boolean = false,
    val detail: CardDetailUi? = null,
    /** Carte de la main adverse révélée par Premiers mots (null sans effet). */
    val seenOpponentCard: CardFaceUi? = null,
    /** Fuite de Scénario : la main adverse à découvert ; null tant qu'elle est secrète. */
    val opponentHand: List<CardFaceUi>? = null,
    /** Rushes : les cartes entre lesquelles choisir ; vide hors choix. */
    val rushes: List<CardFaceUi> = emptyList(),
    /** Titre de la carte posée qui attend un choix (Choisis ton histoire) ; null sans choix en attente. */
    val choicePrompt: String? = null,
    val log: List<String> = emptyList(),
    val seed: Long = 0L,
    val gameId: Int = 0,
    /** Outil de test : réglages de la salle de test en cours (null en partie normale). */
    val roomTest: RoomTestSetup? = null,
    val decks: List<DeckOption> = emptyList(),
    val playerDeckId: String = "",
    val opponentDeckId: String = "",
    val playerName: String = "Vous",
    val opponentName: String = "Adversaire",
    /** Chemins TMDB des affiches des deux decks : l'écran les précharge pour que les cartes n'apparaissent pas vides. */
    val posterPaths: List<String> = emptyList(),
    /** Partie en ligne : attente, réclamation, erreurs réseau et fins spéciales ; null en solo. */
    val online: OnlineBattleUi? = null,
) {
    val isFinished: Boolean get() = endGame != null

    /** Une seule consigne claire, juste au-dessus de la main. */
    val instruction: String
        get() = if (selectedTitle != null) "$selectedTitle : touchez une salle" else "Glissez une carte sur une salle"
}
