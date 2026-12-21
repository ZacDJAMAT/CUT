package com.saturne.cut.domain.account

/**
 * Accès donnés à l'utilisateur courant.
 * @property devTab outils de test (simulateur de tirage)
 * @property battleDebugTools outils de debug de l'écran de combat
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
     * @param debuggableBuild build debuggable : seuls les outils de debug du combat en dépendent
     */
    fun resolve(role: Role?, debuggableBuild: Boolean): Access {
        val privileged = when (role) {
            Role.TESTER, Role.ADMIN -> true
            Role.PLAYER, null -> false
        }
        return Access(
            // Les outils de test suivent le rôle seul : un joueur ne les voit jamais, même sur une build debug
            devTab = privileged,
            // Une build debuggable garde les outils de debug du combat, quel que soit le rôle
            battleDebugTools = debuggableBuild || privileged,
            // Changer un rôle passe par les règles Firestore, qui n'acceptent qu'un administrateur : la build n'y change rien
            manageRoles = role == Role.ADMIN,
            // Le solde est un champ du profil que les règles Firestore laissent écrire à son propriétaire : le rôle seul décide ici
            editWallet = role == Role.ADMIN,
            // Comme les outils de test : le rôle seul, jamais la build (un joueur garde la recharge en debug)
            canRefillPacks = privileged,
        )
    }
}
