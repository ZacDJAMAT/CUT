package com.saturne.cut.domain.account

/**
 * Méthode de connexion d'un compte : elle décide de la réinitialisation et de la confirmation proposées.
 * Chaque méthode a ses propres comptes (Firebase « un compte par fournisseur ») : une même adresse peut avoir
 * un compte CUT et un compte Google distincts, chacun avec sa collection et son rôle.
 * @property storageKey valeur écrite dans le profil (`users/{uid}.authMethod`), indépendante du nom Kotlin
 */
enum class AuthMethod(val storageKey: String) {
    /** Compte CUT : e-mail et mot de passe. */
    EMAIL("email"),

    /** Compte Google. */
    GOOGLE("google");

    companion object {
        /** Identifiant Firebase du fournisseur Google. */
        const val GOOGLE_PROVIDER_ID = "google.com"

        /**
         * Méthode d'un compte d'après ses fournisseurs : un compte n'en a qu'un, Google ou mot de passe.
         * Repli sur le compte CUT si Google n'y figure pas (fournisseur inconnu, liste vide).
         */
        fun fromProviders(providerIds: Collection<String>): AuthMethod =
            if (GOOGLE_PROVIDER_ID in providerIds) GOOGLE else EMAIL

        /** Méthode enregistrée dans le profil ; null pour un profil plus ancien que ce champ ou une valeur inconnue. */
        fun fromStorage(value: String?): AuthMethod? = entries.firstOrNull { it.storageKey == value }
    }
}

/** Preuve d'identité redemandée avant une opération sensible (suppression du compte). */
sealed interface ReauthProof {

    /** Mot de passe du compte CUT ; jamais affiché dans les journaux. */
    class Password(val password: String) : ReauthProof {
        override fun toString() = "Password(***)"
    }

    /** Jeton d'identité Google fraîchement obtenu ; jamais affiché dans les journaux. */
    class GoogleToken(val idToken: String) : ReauthProof {
        override fun toString() = "GoogleToken(***)"
    }
}
