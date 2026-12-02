package com.saturne.cut.ui.screens.auth

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.DisplayNameIssue
import com.saturne.cut.domain.account.DisplayNameRules

/**
 * Messages en français des échecs de compte. Les identifiants invalides restent volontairement vagues
 * (« e-mail ou mot de passe incorrect ») : préciser lequel dirait à un tiers qu'une adresse a un compte.
 */
object AccountErrorMessages {

    fun forKind(kind: AccountErrorKind): String = when (kind) {
        AccountErrorKind.INVALID_CREDENTIALS -> "E-mail ou mot de passe incorrect."
        AccountErrorKind.INVALID_EMAIL -> "Adresse e-mail invalide."
        AccountErrorKind.EMAIL_ALREADY_IN_USE -> "Un compte CUT existe déjà avec cette adresse e-mail."
        AccountErrorKind.WEAK_PASSWORD -> "Mot de passe trop faible : au moins $MIN_PASSWORD_LENGTH_CHARS caractères."
        AccountErrorKind.TOO_MANY_REQUESTS -> "Trop de tentatives. Réessayez dans quelques minutes."
        AccountErrorKind.NETWORK -> "Connexion impossible : vérifiez votre accès à Internet."
        AccountErrorKind.RECENT_LOGIN_REQUIRED -> "Par sécurité, confirmez à nouveau votre mot de passe."
        AccountErrorKind.PERMISSION_DENIED -> "Action refusée pour ce compte."
        AccountErrorKind.INVALID_DISPLAY_NAME -> forDisplayName(DisplayNameIssue.TOO_SHORT)
        AccountErrorKind.ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL ->
            "Cette adresse e-mail a déjà un compte CUT : connectez-vous avec votre e-mail et votre mot de passe."
        AccountErrorKind.WRONG_ACCOUNT -> "Ce n'est pas le compte connecté : choisissez le même compte."
        AccountErrorKind.NO_GOOGLE_ACCOUNT ->
            "Aucun compte Google sur cet appareil. Ajoutez-en un dans les paramètres Android, puis réessayez."
        AccountErrorKind.GOOGLE_UNAVAILABLE ->
            "Connexion avec Google impossible pour le moment. Réessayez, ou utilisez votre compte CUT."
        AccountErrorKind.PREVIOUS_ACCOUNT_UNSAVED ->
            "Des cartes du compte précédent ne sont pas encore sauvegardées : reconnecte-toi d'abord à ce compte."
        AccountErrorKind.UNAVAILABLE -> "Les comptes ne sont pas disponibles dans cette version de l'application."
        AccountErrorKind.UNKNOWN -> "Une erreur inattendue est survenue. Réessayez."
    }

    /** Variante pour une confirmation par mot de passe seul (suppression du compte) : l'e-mail n'y est pas saisi. */
    fun forPasswordConfirmation(kind: AccountErrorKind): String = when (kind) {
        AccountErrorKind.INVALID_CREDENTIALS -> "Mot de passe incorrect."
        else -> forKind(kind)
    }

    /** Variante pour la connexion ou la confirmation par Google : aucun mot de passe n'y est saisi. */
    fun forGoogle(kind: AccountErrorKind): String = when (kind) {
        AccountErrorKind.INVALID_CREDENTIALS -> "Google a refusé la connexion. Réessayez."
        AccountErrorKind.RECENT_LOGIN_REQUIRED -> "Par sécurité, confirmez à nouveau avec Google."
        else -> forKind(kind)
    }

    /** Les deux raisons partagent un message : il rappelle la longueur attendue. */
    fun forDisplayName(issue: DisplayNameIssue): String = when (issue) {
        DisplayNameIssue.TOO_SHORT, DisplayNameIssue.TOO_LONG ->
            "Le pseudo doit faire entre ${DisplayNameRules.MIN_LENGTH_CHARS} et ${DisplayNameRules.MAX_LENGTH_CHARS} caractères."
    }

    /** Longueur minimale d'un mot de passe imposée par Firebase Auth. */
    const val MIN_PASSWORD_LENGTH_CHARS = 6
}
