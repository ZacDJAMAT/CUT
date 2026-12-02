package com.saturne.cut.domain.account

/** Utilisateur authentifié, tel que vu par la passerelle d'authentification. */
data class AuthUser(
    val uid: String,
    val email: String,
)

/**
 * Profil d'un compte CUT (document `users/{uid}`).
 * @property createdAtMillis date d'inscription ; null tant que l'horodatage serveur n'est pas revenu
 * @property showcase vitrine choisie par l'utilisateur ; null = vitrine automatique (meilleures cartes)
 */
data class UserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val role: Role,
    val createdAtMillis: Long?,
    val showcase: List<String>?,
)

/** État de la session sur l'appareil. */
sealed interface SessionState {
    /** Build sans configuration Firebase : les comptes n'existent pas, on joue en invité. */
    data object Unavailable : SessionState

    /** Aucun compte connecté : la collection de l'appareil est la collection invitée. */
    data object Guest : SessionState

    /**
     * Compte connecté.
     * @property profile null tant que le document de profil n'est pas lu (ou pas encore créé)
     */
    data class SignedIn(val user: AuthUser, val profile: UserProfile?) : SessionState
}
