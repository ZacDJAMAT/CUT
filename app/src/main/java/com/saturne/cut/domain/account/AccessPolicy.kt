package com.saturne.cut.domain.account

/**
 * Accès donnés à l'utilisateur courant.
 * @property devTab onglet « Tests DEV » (simulateur de tirage)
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
     * @param debuggableBuild build debuggable : les développeurs gardent tous leurs outils, quel que soit le rôle
     */
    fun resolve(role: Role?, debuggableBuild: Boolean): Access {
        val privileged = when (role) {
            Role.TESTER, Role.ADMIN -> true
            Role.PLAYER, null -> false
        }
        val tools = debuggableBuild || privileged
        return Access(
            devTab = tools,
            battleDebugTools = tools,
            // Changer un rôle passe par les règles Firestore, qui n'acceptent qu'un administrateur : la build n'y change rien
            manageRoles = role == Role.ADMIN,
        )
    }
}
