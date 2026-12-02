package com.saturne.cut.ui.screens.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.accountErrorKind
import com.saturne.cut.ui.screens.auth.AccountErrorMessages
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Liste paginée des comptes et changement de leur rôle. Les règles Firestore font foi : un non-administrateur
 * qui atteindrait cet écran verrait ses demandes refusées.
 */
class RoleAdminViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.appContainer
    private val profiles = container.profileStore

    private val _uiState = MutableStateFlow(RoleAdminUiState())
    val uiState: StateFlow<RoleAdminUiState> = _uiState.asStateFlow()

    private var paging: Job? = null

    /** Ouverture de l'écran : la liste repart de la première page, les rôles ont pu changer entre-temps. */
    fun onOpened() {
        paging?.cancel()
        val selfUid = (container.sessionRepository.state.value as? SessionState.SignedIn)?.user?.uid
        _uiState.value = RoleAdminUiState(selfUid = selfUid)
        loadPage(afterCursor = null)
    }

    fun onLoadMore() {
        val state = _uiState.value
        if (!state.canLoadMore) return
        loadPage(state.nextCursor)
    }

    fun onRoleChange(uid: String, role: Role) {
        val state = _uiState.value
        if (!RoleAdminRules.canEdit(state, uid) || state.users.none { it.uid == uid && it.role != role }) return
        _uiState.update { it.copy(updatingUid = uid, error = null) }
        viewModelScope.launch {
            val result = profiles.setRole(uid, role)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { RoleAdminRules.withRole(current, uid, role) },
                    onFailure = { current.copy(updatingUid = null, error = AccountErrorMessages.forKind(it.accountErrorKind)) },
                )
            }
        }
    }

    private fun loadPage(afterCursor: UserCursor?) {
        _uiState.update { it.copy(loading = true, error = null) }
        paging = viewModelScope.launch {
            val result = profiles.listUsers(afterCursor)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { RoleAdminRules.appendPage(current, it) },
                    onFailure = { current.copy(loading = false, error = AccountErrorMessages.forKind(it.accountErrorKind)) },
                )
            }
        }
    }
}
