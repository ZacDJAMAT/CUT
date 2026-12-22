package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.battle.model.TurnPlan

/**
 * Coup d'un joueur pour un tour, tel qu'il voyage entre les deux appareils. Les ids sont ceux de l'état canonique (le
 * miroir ne les renumérote pas) : le même coup s'applique tel quel des deux côtés.
 *
 * [rushesPick] : carte gardée parmi les Rushes proposés à l'ouverture du tour, null s'il n'y en avait pas (ou pas de
 * choix : le moteur choisit alors d'office). [digest] : [StateDigest] de l'état canonique à l'ouverture du tour, avant
 * les choix des Rushes ; il doit être égal à celui de l'adversaire, sinon les deux parties ont divergé.
 */
data class OnlineTurn(val plan: TurnPlan, val rushesPick: Int?, val digest: String)

/**
 * Coup adverse reçu : décodé, ou illisible (hors bornes, champ manquant), ce qui termine la partie en « coup invalide ».
 * [Valid.createdAtMillis] : instant où le serveur a enregistré le coup (il sert à recaler le chrono d'un tour repris) ; null
 * s'il n'est pas encore posé. [Valid.forfeit] : le coup est un tour par défaut écrit à la place d'un adversaire absent.
 */
sealed interface IncomingTurn {
    data class Valid(val turn: OnlineTurn, val createdAtMillis: Long? = null, val forfeit: Boolean = false) : IncomingTurn
    data object Malformed : IncomingTurn
}
