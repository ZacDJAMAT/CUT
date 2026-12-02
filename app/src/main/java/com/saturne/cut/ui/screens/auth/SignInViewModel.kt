package com.saturne.cut.ui.screens.auth

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saturne.cut.appContainer
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.accountErrorKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Connexion et création d'un compte CUT. Une réussite n'a rien à afficher ici : la session passe à « connecté »
 * et le profil remplace ce formulaire.
 */
class SignInViewModel(application: Application) : AndroidViewModel(application) {

    private val sessions = application.appContainer.sessionRepository

    private val _uiState = MutableStateFlow(SignInUiState())
    val uiState: StateFlow<SignInUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) = _uiState.update { it.copy(email = email.trim(), error = null, info = null) }

    fun onPasswordChange(password: String) = _uiState.update { it.copy(password = password, error = null, info = null) }

    fun onDisplayNameChange(displayName: String) = _uiState.update { it.copy(displayName = displayName, error = null, info = null) }

    /** Passe de la connexion à la création de compte (et inversement) ; le pseudo est proposé d'après l'e-mail. */
    fun onModeChange(mode: SignInMode) = _uiState.update { state ->
        val suggestedName = if (mode == SignInMode.SIGN_UP && state.displayName.isBlank() && state.email.isNotBlank()) {
            DisplayNameRules.defaultFor(state.email)
        } else {
            state.displayName
        }
        state.copy(mode = mode, displayName = suggestedName, error = null, info = null)
    }

    fun onSubmit() {
        val state = _uiState.value
        if (state.busy) return
        SignInValidation.submitIssue(state)?.let { issue ->
            _uiState.update { it.copy(error = issue, info = null) }
            return
        }
        _uiState.update { it.copy(busy = true, error = null, info = null) }
        viewModelScope.launch {
            val result = when (state.mode) {
                SignInMode.SIGN_IN -> sessions.signIn(state.email, state.password)
                SignInMode.SIGN_UP -> sessions.signUp(state.email, state.password, state.displayName)
            }
            _uiState.update { current ->
                result.fold(
                    // Le mot de passe n'est pas gardé en mémoire une fois connecté
                    onSuccess = { current.copy(busy = false, password = "") },
                    onFailure = { current.copy(busy = false, error = AccountErrorMessages.forKind(it.accountErrorKind)) },
                )
            }
        }
    }

    /** « Mot de passe oublié » : envoie l'e-mail de réinitialisation à l'adresse saisie. */
    fun onForgotPassword() {
        val state = _uiState.value
        if (state.busy) return
        SignInValidation.resetIssue(state.email)?.let { issue ->
            _uiState.update { it.copy(error = issue, info = null) }
            return
        }
        _uiState.update { it.copy(busy = true, error = null, info = null) }
        viewModelScope.launch {
            val result = sessions.sendPasswordReset(state.email)
            _uiState.update { current ->
                result.fold(
                    onSuccess = { current.copy(busy = false, info = "E-mail de réinitialisation envoyé à ${state.email}.") },
                    onFailure = { current.copy(busy = false, error = AccountErrorMessages.forKind(it.accountErrorKind)) },
                )
            }
        }
    }
}
