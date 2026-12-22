package com.saturne.cut.ui.screens.battle.online

import androidx.compose.runtime.Immutable
import com.saturne.cut.domain.battle.online.EndReason

/** Issue d'un match en ligne pour le joueur de cet appareil. */
enum class OnlineResult { WON, LOST, NO_WINNER }

/** Fin d'un match autre que la fin aux points (abandon, délai, coup invalide, désynchronisation). */
@Immutable
data class OnlineEnding(val reason: EndReason, val result: OnlineResult)

/**
 * Ce que l'écran de combat montre en plus en ligne ; null en solo. [waiting] : mon coup est parti, celui de l'adversaire
 * n'est pas encore là. [networkError] : une écriture ou
 * une lecture n'a pas abouti, l'écran propose de réessayer. [ending] : fin spéciale à annoncer ; null pendant la partie
 * et pour une fin aux points (l'écran de fin du combat s'en charge). [over] : le match est terminé.
 */
@Immutable
data class OnlineBattleUi(
    val opponentName: String,
    val waiting: Boolean = false,
    val networkError: Boolean = false,
    val ending: OnlineEnding? = null,
    val over: Boolean = false,
    /** Mise du match (recherche d'adversaire) ; null pour un match entre amis : le Clap! reste alors décoratif. */
    val stake: OnlineStakeUi? = null,
    /**
     * Mon coup de ce tour n'est pas parti : il aurait accepté un Clap! adverse pas encore vu. Le joueur le rejoue
     * (le chrono lui laisse du temps), rien ne part tout seul.
     */
    val replayTurn: Boolean = false,
)

/**
 * Mise d'un match public, en billets. [stake] : en jeu maintenant (ce que coûte quitter) ; [next] : ce qu'elle vaudra
 * quand les Clap! en attente seront acceptés, null sans Clap! en attente ; [canClap] : le Clap! est possible maintenant ;
 * [clapped] : mon Clap! est fait ; [opponentClapTurn] : tour du Clap! adverse pas encore accepté, null sinon ; [net] :
 * gain (négatif : perte) une fois le match fini, null avant. [blocked] : pourquoi le Clap! est grisé, null s'il est
 * possible ou si la partie est finie. [confirming] : la fin est connue ici mais pas encore enregistrée dans le match (le
 * gain attend sa confirmation).
 */
@Immutable
data class OnlineStakeUi(
    val stake: Int,
    val next: Int? = null,
    val canClap: Boolean = false,
    val clapped: Boolean = false,
    val opponentClapTurn: Int? = null,
    val net: Int? = null,
    val blocked: ClapBlock? = null,
    val confirming: Boolean = false,
    /** Le coup de ce tour accepte le Clap! adverse (sinon ce sera celui du tour suivant). */
    val acceptsNow: Boolean = false,
    /** Billets que j'ai engagés (la mise en jeu, plus mon propre Clap! en attente). */
    val engaged: Int = stake,
    /** Mon solde avant la mise, pour la cagnotte affichée ; null s'il est inconnu (reprise d'un match). */
    val balance: Int? = null,
)

/** Raison d'un Clap! grisé, expliquée au toucher. */
enum class ClapBlock {
    /** Mon Clap! est déjà fait. */
    USED,
    /** Passé le dernier tour où l'on peut claper. */
    LATE,
    /** Mon coup de ce tour est déjà parti. */
    MOVE_SENT,
    /** La mise suivante dépasserait le plafond d'un des deux joueurs. */
    CAP,
}
