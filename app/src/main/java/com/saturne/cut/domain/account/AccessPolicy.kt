package com.saturne.cut.domain.account

/**
 * Accès donnés à l'utilisateur courant.
 * @property devTab outils de test (simulateur de tirage)
 * @property battleDebugTools outils de debug de l'écran de combat
 * @property manageRoles gestion des rôles des autres comptes
 */
data class Access(
    val devTab: Boolean,
    val battleDebugTools: Boolean,
    val manageRoles: Boolean,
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
            // Combat gelé : sa règle reste celle d'avant (une build debuggable garde ses outils)
            battleDebugTools = debuggableBuild || privileged,
            // Changer un rôle passe par les règles Firestore, qui n'acceptent qu'un administrateur : la build n'y change rien
            manageRoles = role == Role.ADMIN,
        )
    }
}
