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
    /** L'adresse du compte Google est déjà inscrite avec un mot de passe (compte CUT). */
    ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL,
    /** La confirmation a été faite avec un autre compte que celui qui est connecté. */
    WRONG_ACCOUNT,
    /** Aucun compte Google sur l'appareil à proposer. */
    NO_GOOGLE_ACCOUNT,
    /** Connexion Google impossible ici (services Google absents, configuration incomplète). */
    GOOGLE_UNAVAILABLE,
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

/** Authentification : compte CUT (e-mail et mot de passe) ou compte Google. */
interface AuthGateway {
    /** Utilisateur connecté, émis à chaque changement (connexion, déconnexion, session révoquée). */
    val currentUser: Flow<AuthUser?>

    /** Utilisateur connecté à l'instant, sans attendre : sert d'état initial. */
    fun currentUserNow(): AuthUser?

    suspend fun signIn(email: String, password: String): Result<AuthUser>
    suspend fun signUp(email: String, password: String): Result<AuthUser>
    suspend fun sendPasswordReset(email: String): Result<Unit>

    /** Connexion (ou création du compte s'il n'existe pas) avec le jeton d'identité d'un compte Google. */
    suspend fun signInWithGoogle(idToken: String): Result<AuthUser>

    /** Confirme l'identité de l'utilisateur courant, exigé avant une opération sensible. */
    suspend fun reauthenticate(proof: ReauthProof): Result<Unit>
    suspend fun deleteCurrentUser(): Result<Unit>
    fun signOut()
}

/**
 * Mémoire des identifiants de l'appareil (sélecteur de comptes Google). La vider à la déconnexion
 * fait revenir le choix du compte à la connexion suivante au lieu d'une reconnexion automatique.
 */
fun interface CredentialStateCleaner {
    /** Échec toléré : la déconnexion du compte a déjà eu lieu. */
    suspend fun clear()

    companion object {
        /** Build sans connexion Google : rien à oublier. */
        val NONE = CredentialStateCleaner {}
    }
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

    /**
     * Profil lu sur le serveur, jamais dans le cache : null seulement si le document n'existe pas sur le serveur ;
     * un échec (réseau, droits) n'est jamais confondu avec un profil absent.
     */
    suspend fun fetchProfileFromServer(uid: String): Result<UserProfile?>

    /** Crée le profil (rôle joueur, méthode de connexion) s'il n'existe pas encore ; ne touche pas à un profil existant. */
    suspend fun createProfileIfMissing(uid: String, email: String, displayName: String, authMethod: AuthMethod): Result<Unit>
    suspend fun updateDisplayName(uid: String, displayName: String): Result<Unit>

    /** @param cardIds vitrine choisie, dans l'ordre ; une liste vide est enregistrée telle quelle */
    suspend fun updateShowcase(uid: String, cardIds: List<String>): Result<Unit>
    suspend fun setRole(uid: String, role: Role): Result<Unit>

    /** Enregistre l'avancement du tutoriel ; les règles refusent tout recul. */
    suspend fun updateTutorialProgress(uid: String, progress: AccountTutorialProgress): Result<Unit>

    /**
     * Ajoute [billets] et [statuettes] (négatifs pour une dépense) au portefeuille du compte, par incrément : deux appareils
     * qui écrivent en même temps ne s'écrasent pas. Une écriture hors ligne reste en attente et part à la reconnexion.
     */
    suspend fun adjustWallet(uid: String, billets: Int, statuettes: Int): Result<Unit>

    /**
     * Comme [adjustWallet], mais rend la main dès que l'écriture est appliquée sur l'appareil, sans attendre le serveur :
     * un achat écrit ses cartes aussitôt débité, même hors ligne. Un refus du serveur corrige ensuite le solde affiché.
     * Par défaut, identique à [adjustWallet] (passerelles sans cache local).
     */
    suspend fun adjustWalletLocally(uid: String, billets: Int, statuettes: Int): Result<Unit> =
        adjustWallet(uid, billets, statuettes)

    /**
     * Enregistre l'ancre de recharge des packs ([anchorMs], voir `PackRefill`). Comme [adjustWallet], n'attend pas
     * l'accusé du serveur hors ligne : l'ouverture d'un pack ne dépend pas du réseau.
     */
    suspend fun updatePackRefill(uid: String, anchorMs: Long): Result<Unit>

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
