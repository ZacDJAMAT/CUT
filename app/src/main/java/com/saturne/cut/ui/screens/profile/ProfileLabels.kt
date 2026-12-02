package com.saturne.cut.ui.screens.profile

import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.DisplayNameRules
import com.saturne.cut.domain.account.Role
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Textes du profil dérivés des données du compte. */
object ProfileLabels {

    private val MEMBER_SINCE_FORMAT = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH)

    /** Nom du rôle tel que montré au joueur. */
    fun role(role: Role): String = when (role) {
        Role.PLAYER -> "Joueur"
        Role.TESTER -> "Testeur"
        Role.ADMIN -> "Administrateur"
    }

    /** Méthode de connexion telle que montrée au joueur (« Connexion : Google »). */
    fun authMethod(method: AuthMethod): String = when (method) {
        AuthMethod.EMAIL -> "Compte CUT"
        AuthMethod.GOOGLE -> "Google"
    }

    /**
     * Ligne d'un compte dans l'administration des rôles (« cut@x.com · Google ») : un compte CUT et un compte
     * Google peuvent avoir la même adresse. Un profil ancien, sans méthode enregistrée, n'affiche que l'e-mail.
     */
    fun accountLine(email: String, method: AuthMethod?): String =
        method?.let { "$email$ACCOUNT_LINE_SEPARATOR${authMethod(it)}" } ?: email

    /**
     * Date d'inscription (« 3 décembre 2026 ») dans le fuseau [zone] ; null tant que l'horodatage serveur
     * n'est pas revenu : mieux vaut ne rien afficher qu'une date fausse.
     */
    fun memberSince(createdAtMillis: Long?, zone: ZoneId = ZoneId.systemDefault()): String? =
        createdAtMillis?.let { MEMBER_SINCE_FORMAT.format(Instant.ofEpochMilli(it).atZone(zone)) }

    /** Initiale de l'avatar ; un pseudo vide (profil pas encore lu) donne le repli. */
    fun avatarInitial(displayName: String): String = DisplayNameRules.initialOf(displayName) ?: AVATAR_FALLBACK

    private const val AVATAR_FALLBACK = "?"
    private const val ACCOUNT_LINE_SEPARATOR = " · "
}
