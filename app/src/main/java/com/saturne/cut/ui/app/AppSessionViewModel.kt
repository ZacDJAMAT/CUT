package com.saturne.cut.ui.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.Access
import com.saturne.cut.domain.account.AccessPolicy
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.SessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Ce que l'habillage de l'app (barre de navigation, outils) doit savoir de la session.
 * @property avatarInitial initiale du pseudo affichée sur l'onglet Profil ; null hors connexion
 */
data class AppChromeState(
    val access: Access = AccessPolicy.resolve(role = null, debuggableBuild = false),
    val avatarInitial: String? = null,
)

/** Traduit la session de compte en droits d'accès et en habillage pour [CutAppScaffold]. */
class AppSessionViewModel(application: Application) : AndroidViewModel(application) {

    /** Build debuggable (source unique : l'AppContainer), entrée de [AccessPolicy]. */
    private val debuggableBuild = application.appContainer.debuggableBuild

    private val _uiState = MutableStateFlow(chromeFor(SessionState.Guest))
    val uiState: StateFlow<AppChromeState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            application.appContainer.sessionRepository.state.collect { session ->
                _uiState.update { chromeFor(session) }
            }
        }
    }

    private fun chromeFor(session: SessionState): AppChromeState = when (session) {
        SessionState.Unavailable, SessionState.Guest -> AppChromeState(
            access = AccessPolicy.resolve(role = null, debuggableBuild),
        )
        is SessionState.SignedIn -> AppChromeState(
            access = AccessPolicy.resolve(session.profile?.role, debuggableBuild),
            avatarInitial = DisplayNameRules.initialOf(session.shownDisplayName),
        )
    }
}
