package com.saturne.cut.ui.screens.auth

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.DisplayNameRules

/** Connexion à un compte existant, ou création d'un compte. */
enum class SignInMode { SIGN_IN, SIGN_UP }

/**
 * Formulaire du compte CUT.
 * @property busy une demande est en cours : le formulaire est figé
 * @property error message à afficher sous le formulaire, déjà traduit
 * @property info confirmation neutre (e-mail de réinitialisation envoyé)
 */
data class SignInUiState(
    val mode: SignInMode = SignInMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val displayName: String = "",
    val busy: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

/**
 * Vérifications faites avant d'appeler le serveur : elles évitent un aller-retour voué à l'échec
 * et donnent un message plus précis que celui du serveur.
 */
object SignInValidation {

    /** @return le message du premier problème du formulaire, ou null s'il peut être envoyé */
    fun submitIssue(state: SignInUiState): String? = when {
        state.email.isBlank() -> "Saisissez votre adresse e-mail."
        state.password.isEmpty() -> "Saisissez votre mot de passe."
        state.mode == SignInMode.SIGN_UP && state.password.length < AccountErrorMessages.MIN_PASSWORD_LENGTH_CHARS ->
            AccountErrorMessages.forKind(AccountErrorKind.WEAK_PASSWORD)
        state.mode == SignInMode.SIGN_UP -> DisplayNameRules.validate(state.displayName)?.let(AccountErrorMessages::forDisplayName)
        else -> null
    }

    /** @return le message si l'adresse manque pour envoyer l'e-mail de réinitialisation, sinon null */
    fun resetIssue(email: String): String? = if (email.isBlank()) "Saisissez d'abord votre adresse e-mail." else null
}
