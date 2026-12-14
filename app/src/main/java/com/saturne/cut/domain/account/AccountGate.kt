package com.saturne.cut.domain.account

/** Ce que l'app affiche selon la session : attente du rattachement, écran de connexion, ou l'app elle-même. */
enum class AppGate { LOADING, SIGN_IN, READY }

/** Connexion obligatoire : pur, testé par AccountGateTest. */
object AccountGate {
    /** Clé de la session d'une build sans comptes : on y joue en invité. */
    const val GUEST_KEY = "guest"

    /**
     * Build sans Firebase : l'app, en invité. Personne de connecté : l'écran de connexion. Compte connecté dont la collection
     * n'est pas encore rattachée (ou rattachée à un autre compte) : attente, l'app n'affiche rien d'un autre compte.
     */
    fun gateOf(state: SessionState, active: ActiveSession?): AppGate = when (state) {
        SessionState.Unavailable -> AppGate.READY
        SessionState.Guest -> AppGate.SIGN_IN
        is SessionState.SignedIn -> if (active?.uid == state.user.uid) AppGate.READY else AppGate.LOADING
    }

    /**
     * Clé de la session affichée ([GUEST_KEY] sans comptes, l'uid sinon), null hors de l'app : l'état des écrans lui
     * appartient et disparaît quand elle change.
     */
    fun sessionKeyOf(state: SessionState, active: ActiveSession?): String? = when {
        gateOf(state, active) != AppGate.READY -> null
        state is SessionState.SignedIn -> state.user.uid
        else -> GUEST_KEY
    }
}
