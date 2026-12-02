package com.saturne.cut.domain.account

import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.flow.Flow

/** Catégorie d'échec d'une opération de compte : l'interface la traduit en message pour le joueur. */
enum class AccountErrorKind {
    INVALID_CREDENTIALS,
    INVALID_EMAIL,
    EMAIL_ALREADY_IN_USE,
    WEAK_PASSWORD,
    TOO_MANY_REQUESTS,
    NETWORK,
    RECENT_LOGIN_REQUIRED,
    PERMISSION_DENIED,
    INVALID_DISPLAY_NAME,
    /** Des cartes d'un autre compte, déconnecté sans prévenir, attendent encore d'être envoyées. */
    PREVIOUS_ACCOUNT_UNSAVED,
    UNAVAILABLE,
    UNKNOWN,
}

/** Échec transporté par les [Result] des passerelles : seule la catégorie compte pour l'appelant. */
class AccountException(val kind: AccountErrorKind, cause: Throwable? = null) : Exception(kind.name, cause)

/** Catégorie d'un échec quelconque ; [AccountErrorKind.UNKNOWN] s'il ne vient pas d'une passerelle. */
val Throwable.accountErrorKind: AccountErrorKind
    get() = (this as? AccountException)?.kind ?: AccountErrorKind.UNKNOWN

/** Authentification par compte CUT (e-mail et mot de passe). */
interface AuthGateway {
    /** Utilisateur connecté, émis à chaque changement (connexion, déconnexion, session révoquée). */
    val currentUser: Flow<AuthUser?>

    /** Utilisateur connecté à l'instant, sans attendre : sert d'état initial. */
    fun currentUserNow(): AuthUser?

    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun signUp(email: String, password: String): Result<AuthUser>
    suspend fun sendPasswordReset(email: String): Result<Unit>

    /** Confirme le mot de passe de l'utilisateur courant, exigé avant une opération sensible. */
    suspend fun reauthenticate(password: String): Result<Unit>
    suspend fun deleteCurrentUser(): Result<Unit>
    fun signOut()
}

/**
 * Position dans la liste des comptes triée par e-mail. L'identifiant départage deux documents de même e-mail
 * (ou sans e-mail) : sans lui, la pagination pourrait sauter ou répéter des comptes.
 */
data class UserCursor(val email: String, val uid: String)

/** Une page de la liste des comptes (administration des rôles). */
data class UserPage(
    val users: List<UserProfile>,
    /** Curseur à passer pour la page suivante ; null s'il n'y en a plus. */
    val nextCursor: UserCursor?,
)

/** Profils distants (`users/{uid}`). */
interface ProfileStore {
    /** Profil observé en temps réel ; null tant que le document n'existe pas. */
    fun observeProfile(uid: String): Flow<UserProfile?>

    /** Crée le profil (rôle joueur) s'il n'existe pas encore ; ne touche pas à un profil existant. */
    suspend fun createProfileIfMissing(uid: String, email: String, displayName: String): Result<Unit>
    suspend fun updateDisplayName(uid: String, displayName: String): Result<Unit>

    /** @param cardIds vitrine choisie ; null revient à la vitrine automatique */
    suspend fun updateShowcase(uid: String, cardIds: List<String>?): Result<Unit>
    suspend fun setRole(uid: String, role: Role): Result<Unit>

    /** Comptes triés par e-mail, par pages ; [afterCursor] vient de [UserPage.nextCursor]. */
    suspend fun listUsers(afterCursor: UserCursor?): Result<UserPage>
    suspend fun deleteProfile(uid: String): Result<Unit>
}

/** Collection distante (`users/{uid}/cards/{cardId}`). */
interface RemoteCollectionStore {
    suspend fun fetchAllCards(uid: String): Result<List<RemoteCard>>

    /** Cartes ajoutées ou modifiées à distance (la première émission contient toute la collection). */
    fun observeCardChanges(uid: String): Flow<List<RemoteCard>>

    /** Écrit, pour la session [sessionId], le nombre d'exemplaires obtenus sur cet appareil. */
    suspend fun pushCards(uid: String, sessionId: String, cards: List<OwnedCard>): Result<Unit>
    suspend fun deleteAllCards(uid: String): Result<Unit>
}
