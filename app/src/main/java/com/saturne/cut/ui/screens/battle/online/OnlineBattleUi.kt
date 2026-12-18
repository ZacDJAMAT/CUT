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
 * n'est pas encore là. [claimable] : le délai est passé, la victoire peut être réclamée. [networkError] : une écriture ou
 * une lecture n'a pas abouti, l'écran propose de réessayer. [ending] : fin spéciale à annoncer ; null pendant la partie
 * et pour une fin aux points (l'écran de fin du combat s'en charge). [over] : le match est terminé.
 */
@Immutable
data class OnlineBattleUi(
    val opponentName: String,
    val waiting: Boolean = false,
    val claimable: Boolean = false,
    val claiming: Boolean = false,
    val networkError: Boolean = false,
    val ending: OnlineEnding? = null,
    val over: Boolean = false,
)
