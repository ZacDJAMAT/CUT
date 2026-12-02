package com.saturne.cut.ui.screens.admin

import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.UserPage
import com.saturne.cut.domain.account.UserProfile

/**
 * Administration des rôles.
 * @property users comptes déjà chargés, triés par e-mail
 * @property selfUid compte de l'administrateur : sa ligne est figée (il ne peut pas se retirer ses propres droits)
 * @property loading une page est en cours de chargement
 * @property nextCursor curseur de la page suivante ; null quand tout est chargé
 * @property updatingUid compte dont le rôle est en cours d'enregistrement
 */
data class RoleAdminUiState(
    val users: List<UserProfile> = emptyList(),
    val selfUid: String? = null,
    val loading: Boolean = false,
    val nextCursor: UserCursor? = null,
    val updatingUid: String? = null,
    val error: String? = null,
) {
    val canLoadMore: Boolean get() = nextCursor != null && !loading
}

/** Règles de la liste des rôles, sans Android : testées seules. */
object RoleAdminRules {

    /** Un administrateur ne change pas son propre rôle, et une seule modification part à la fois. */
    fun canEdit(state: RoleAdminUiState, uid: String): Boolean = uid != state.selfUid && state.updatingUid == null

    /** Ajoute une page ; un compte déjà présent (page rechargée) n'est pas dupliqué. */
    fun appendPage(state: RoleAdminUiState, page: UserPage): RoleAdminUiState {
        val known = state.users.mapTo(HashSet()) { it.uid }
        return state.copy(users = state.users + page.users.filterNot { it.uid in known }, nextCursor = page.nextCursor, loading = false)
    }

    /** Reflète un changement de rôle enregistré. */
    fun withRole(state: RoleAdminUiState, uid: String, role: Role): RoleAdminUiState =
        state.copy(users = state.users.map { if (it.uid == uid) it.copy(role = role) else it }, updatingUid = null)
}
