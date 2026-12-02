package com.saturne.cut.ui.app

import android.app.Application
import android.content.pm.ApplicationInfo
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

/** Situation du compte, pour l'habillage de l'app (onglet Profil). */
enum class ChromeSession { UNAVAILABLE, GUEST, SIGNED_IN }

/**
 * Ce que l'habillage de l'app (barre de navigation, outils) doit savoir de la session.
 * @property avatarInitial initiale du pseudo affichée sur l'onglet Profil ; null hors connexion ou profil pas encore lu
 */
data class AppChromeState(
    val access: Access = AccessPolicy.resolve(role = null, debuggableBuild = false),
    val session: ChromeSession = ChromeSession.GUEST,
    val avatarInitial: String? = null,
)

/** Traduit la session de compte en droits d'accès et en habillage pour [com.saturne.cut.MainActivity]. */
class AppSessionViewModel(application: Application) : AndroidViewModel(application) {

    /** Build debuggable : entrée de [AccessPolicy], les développeurs gardent tous leurs outils. */
    private val debuggableBuild = (application.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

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
        SessionState.Unavailable -> AppChromeState(
            access = AccessPolicy.resolve(role = null, debuggableBuild),
            session = ChromeSession.UNAVAILABLE,
        )
        SessionState.Guest -> AppChromeState(
            access = AccessPolicy.resolve(role = null, debuggableBuild),
            session = ChromeSession.GUEST,
        )
        is SessionState.SignedIn -> AppChromeState(
            access = AccessPolicy.resolve(session.profile?.role, debuggableBuild),
            session = ChromeSession.SIGNED_IN,
            avatarInitial = session.profile?.displayName?.let(DisplayNameRules::initialOf),
        )
    }
}
