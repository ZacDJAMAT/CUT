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
 * et pour une fin aux points (l'écran de fin du combat s'en charge). [over] : le match est terminé. [resumedTurn] : tour
 * ouvert à la reprise du match (null pour une partie lancée ici) : son annonce et le remplissage de la mise ont déjà eu
 * lieu avant la coupure. [turnClockStartMillis] : instant (horloge de l'appareil) où le chrono du tour ouvert a démarré,
 * null s'il n'a pas encore démarré ; un chrono recréé en cours de tour s'y recale. [idleAlertAtMillis] : instant où l'alerte
 * d'inactivité (lueur rouge et décompte) a commencé, null sans alerte ; son décompte s'y recale.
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
    val resumedTurn: Int? = null,
    val turnClockStartMillis: Long? = null,
    val idleAlertAtMillis: Long? = null,
)

/**
 * Mise d'un match public, en billets. [stake] : mise de chaque joueur maintenant, bonus du dernier tour compris (l'écran
 * affiche le double : la mise des deux) ; [base] : sans ce bonus, ce que les Clap! ont déjà monté ; ; [canClap] : le Clap! est possible maintenant ; [clapped] : mon Clap!
 * est fait ; [opponentClapTurn] : tour du Clap! adverse, null sans Clap! ; [net] : gain (négatif : perte) une fois le
 * match fini, null avant. [blocked] : pourquoi le Clap! est grisé, null s'il est possible ou si la partie est finie.
 * [confirming] : la fin est connue ici mais pas encore enregistrée dans le match (le gain attend sa confirmation).
 */
@Immutable
data class OnlineStakeUi(
    val stake: Int,
    val base: Int = stake,
    val canClap: Boolean = false,
    val clapped: Boolean = false,
    val opponentClapTurn: Int? = null,
    val net: Int? = null,
    val blocked: ClapBlock? = null,
    val confirming: Boolean = false,
    /** Mon solde avant la mise, pour la cagnotte affichée ; null s'il est inconnu (reprise d'un match). */
    val balance: Int? = null,
) {
    /** Le bonus du dernier tour est inclus dans [stake]. */
    val lastTurnBonus: Boolean get() = stake > base
}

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
