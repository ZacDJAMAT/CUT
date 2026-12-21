package com.saturne.cut.ui.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.Access
import com.saturne.cut.domain.account.AccessPolicy
import com.saturne.cut.domain.account.AccountGate
import com.saturne.cut.domain.account.ActiveSession
import com.saturne.cut.domain.account.AppGate
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Ce que l'habillage de l'app (barre de navigation, outils, connexion obligatoire) doit savoir de la session.
 * @property avatarInitial initiale du pseudo affichée sur l'onglet Profil ; null hors connexion
 * @property displayName pseudo du compte, affiché comme nom du joueur au combat ; null hors connexion
 * @property gate écran de connexion, attente du rattachement de la collection, ou l'app
 * @property sessionKey session affichée (voir [AccountGate.sessionKeyOf]) ; l'état des écrans lui appartient
 */
data class AppChromeState(
    val access: Access = AccessPolicy.resolve(role = null, debuggableBuild = false),
    val avatarInitial: String? = null,
    val displayName: String? = null,
    val gate: AppGate = AppGate.LOADING,
    val sessionKey: String? = null,
)

/** Traduit la session de compte en droits d'accès, en habillage et en aiguillage de connexion pour [CutAppScaffold]. */
class AppSessionViewModel(application: Application) : AndroidViewModel(application) {

    /** Build debuggable (source unique : l'AppContainer), entrée de [AccessPolicy]. */
    private val debuggableBuild = application.appContainer.debuggableBuild
    private val sessions = application.appContainer.sessionRepository

    /** Billets et statuettes affichés dans l'en-tête commun ; hors de [uiState] pour que leurs changements ne recomposent pas la coque. */
    private val walletRepository = application.appContainer.walletRepository
    val wallet: StateFlow<Wallet> = walletRepository.wallet

    // État de départ lu tout de suite : l'écran de connexion n'apparaît pas une image avant l'app d'un compte déjà ouvert
    private val _uiState = MutableStateFlow(chromeFor(sessions.state.value, sessions.activeSession.value))
    val uiState: StateFlow<AppChromeState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(sessions.state, sessions.activeSession, ::Pair).collect { (session, active) ->
                _uiState.update { chromeFor(session, active) }
            }
        }
    }

    /** Administrateur : fixe son solde de billets et de statuettes (les bornes sont aussi tenues par le portefeuille). */
    fun setWallet(billets: Int, statuettes: Int) {
        viewModelScope.launch {
            walletRepository.setBalance(Currency.BILLET, billets)
            walletRepository.setBalance(Currency.STATUETTE, statuettes)
        }
    }

    private fun chromeFor(session: SessionState, active: ActiveSession?): AppChromeState {
        val gate = AccountGate.gateOf(session, active)
        val key = AccountGate.sessionKeyOf(session, active)
        return when (session) {
            SessionState.Unavailable, SessionState.Guest -> AppChromeState(
                access = AccessPolicy.resolve(role = null, debuggableBuild),
                gate = gate,
                sessionKey = key,
            )
            is SessionState.SignedIn -> AppChromeState(
                access = AccessPolicy.resolve(session.profile?.role, debuggableBuild),
                avatarInitial = DisplayNameRules.initialOf(session.shownDisplayName),
                displayName = session.shownDisplayName,
                gate = gate,
                sessionKey = key,
            )
        }
    }
}
