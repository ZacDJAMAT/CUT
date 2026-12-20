package com.saturne.cut.domain.account

import com.saturne.cut.domain.wallet.Wallet

/**
 * Utilisateur authentifié, tel que vu par la passerelle d'authentification.
 * @property method méthode de connexion du compte (compte CUT ou Google)
 * @property displayName nom fourni par Google ; sert seulement de pseudo par défaut à la création du profil
 */
data class AuthUser(
    val uid: String,
    val email: String,
    val method: AuthMethod = AuthMethod.EMAIL,
    val displayName: String? = null,
)

/**
 * Profil d'un compte CUT (document `users/{uid}`).
 * @property createdAtMillis date d'inscription ; null tant que l'horodatage serveur n'est pas revenu
 * @property showcase vitrine enregistrée, dans l'ordre ; null = jamais configurée (une liste vide est une vitrine vide)
 * @property authMethod méthode de connexion du compte ; null pour un profil créé avant ce champ.
 *   Elle distingue deux comptes de même e-mail dans l'administration des rôles.
 * @property tutorial avancement du tutoriel enregistré sur le compte (zéro pour un profil créé avant ce champ)
 * @property wallet billets et statuettes du compte (vide pour un profil créé avant ces champs)
 * @property packsRefillAtMillis ancre de recharge des packs (voir `PackRefill`) ; null tant qu'aucun pack ordinaire
 *   n'a été ouvert sur le compte (stock plein)
 */
data class UserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val role: Role,
    val createdAtMillis: Long?,
    val showcase: List<String>?,
    val authMethod: AuthMethod? = null,
    val tutorial: AccountTutorialProgress = AccountTutorialProgress.NONE,
    val wallet: Wallet = Wallet.EMPTY,
    val packsRefillAtMillis: Long? = null,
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
    data class SignedIn(val user: AuthUser, val profile: UserProfile?) : SessionState {
        /**
         * Pseudo à afficher : celui du profil, sinon le pseudo par défaut qu'il recevra. Profil et barre de navigation
         * lisent cette même source, l'avatar ne change donc pas d'initiale en attendant le profil.
         */
        val shownDisplayName: String
            get() = profile?.displayName?.takeIf { it.isNotBlank() } ?: DisplayNameRules.defaultFor(user.email, user.displayName)
    }
}
