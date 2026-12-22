package com.saturne.cut.ui.screens.battle.online

/** Sans geste de jeu pendant ce temps, le compte à rebours d'abandon commence au chrono du tour suivant. */
internal const val IDLE_MILLIS = 90_000L

/** Durée du compte à rebours d'abandon, une fois l'alerte levée. */
internal const val IDLE_COUNTDOWN_MILLIS = 15_000L

/**
 * Inactivité d'un joueur en ligne, à l'heure de l'appareil (horloge murale) et gardée par le ViewModel : quitter l'écran,
 * le recréer ou revenir dans l'app ne la remet pas à zéro. Seul un vrai geste de jeu ([gesture]) l'efface ; le chrono qui
 * envoie le tour tout seul, les reprises et les coups lus n'y touchent pas. Le temps passé à attendre l'adversaire ne compte pas
 * ([waiting]). L'alerte ne se lève qu'à l'ouverture du chrono d'un tour ([clockOpened]) : un délai atteint en cours de tour
 * attend le suivant. [startMillis] : départ du compteur, à la création et à la reprise après la mort du processus (le dernier
 * geste est alors inconnu : on repart de zéro, ce qui ne donne pas de temps de plus au-delà des 60 s d'un tour, recalé sur le
 * serveur).
 */
internal class IdleClock(startMillis: Long) {
    /** Instant du dernier geste, décalé de chaque attente de l'adversaire pour qu'elle ne compte pas. */
    private var anchorMillis = startMillis
    private var waitingSince: Long? = null
    private var checkedTurn = 0

    /** Instant où l'alerte (lueur rouge et décompte) a commencé ; null sans alerte. */
    var alertAtMillis: Long? = null
        private set

    /** Un geste de jeu du joueur : compteur à zéro, alerte arrêtée. */
    fun gesture(now: Long) {
        anchorMillis = now
        waitingSince = waitingSince?.let { now }
        alertAtMillis = null
    }

    /** L'adversaire est attendu ([on]) ou ne l'est plus : ce temps d'attente n'est pas de l'inactivité. */
    fun waiting(now: Long, on: Boolean) {
        val since = waitingSince
        if (on && since == null) waitingSince = now
        if (!on && since != null) {
            anchorMillis += now - since
            waitingSince = null
        }
    }

    /** Le chrono du tour [turn] vient de s'ouvrir ; rend vrai si l'alerte se lève à cet instant (une fois par tour). */
    fun clockOpened(turn: Int, now: Long): Boolean {
        if (turn == checkedTurn) return false
        checkedTurn = turn
        val idle = now - anchorMillis - (waitingSince?.let { now - it } ?: 0L)
        if (alertAtMillis != null || idle < IDLE_MILLIS) return false
        alertAtMillis = now
        return true
    }
}
