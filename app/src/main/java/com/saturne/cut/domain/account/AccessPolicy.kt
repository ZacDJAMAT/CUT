package com.saturne.cut.domain.account

/**
 * Accès donnés à l'utilisateur courant.
 * @property devTab outils de test (simulateur de tirage)
 * @property battleDebugTools outils de test du combat (« Decks de test », « Salles de test ») : administrateurs seulement
 * @property manageRoles gestion des rôles des autres comptes
 * @property editWallet saisie directe de son propre solde de billets et de statuettes (tests)
 * @property canRefillPacks remise du stock de packs à son maximum (tests du tirage) ; le stock, lui, se vide et se recharge comme celui des joueurs
 */
data class Access(
    val devTab: Boolean,
    val battleDebugTools: Boolean,
    val manageRoles: Boolean,
    val editWallet: Boolean,
    val canRefillPacks: Boolean,
)

/** Source unique des droits : un écran ne teste jamais un rôle directement, il lit [Access]. */
object AccessPolicy {
    /**
     * @param role rôle du compte connecté ; null en invité ou tant que le profil n'est pas chargé
     */
    fun resolve(role: Role?): Access {
        val privileged = when (role) {
            Role.TESTER, Role.ADMIN -> true
            Role.PLAYER, null -> false
        }
        return Access(
            // Les droits suivent le rôle seul, jamais la build : une build debug n'ouvre rien de plus
            devTab = privileged,
            battleDebugTools = role == Role.ADMIN,
            // Changer un rôle passe par les règles Firestore, qui n'acceptent qu'un administrateur
            manageRoles = role == Role.ADMIN,
            // Le solde est un champ du profil que les règles Firestore laissent écrire à son propriétaire : le rôle seul décide ici
            editWallet = role == Role.ADMIN,
            // Comme l'onglet de test : testeurs et administrateurs
            canRefillPacks = privileged,
        )
    }
}
