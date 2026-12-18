package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.AuthGateway
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.ReauthProof
import com.saturne.cut.domain.account.RemoteCollectionStore
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.UserPage
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.collection.OwnedCard
import com.saturne.cut.domain.collection.RemoteCard
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf

/**
 * Passerelles d'une build sans Firebase : personne n'est jamais connecté et toute opération de compte
 * échoue avec [AccountErrorKind.UNAVAILABLE]. Aucune classe Firebase n'est touchée.
 */
object UnavailableAccountGateway : AuthGateway, ProfileStore, RemoteCollectionStore {

    private fun <T> unavailable(): Result<T> = Result.failure(AccountException(AccountErrorKind.UNAVAILABLE))

    // --- Authentification ---
    override val currentUser: Flow<AuthUser?> = flowOf(null)
    override fun currentUserNow(): AuthUser? = null
    override suspend fun signIn(email: String, password: String): Result<AuthUser> = unavailable()
    override suspend fun signUp(email: String, password: String): Result<AuthUser> = unavailable()
    override suspend fun sendPasswordReset(email: String): Result<Unit> = unavailable()
    override suspend fun signInWithGoogle(idToken: String): Result<AuthUser> = unavailable()
    override suspend fun reauthenticate(proof: ReauthProof): Result<Unit> = unavailable()
    override suspend fun deleteCurrentUser(): Result<Unit> = unavailable()
    override fun signOut() = Unit

    // --- Profils ---
    override fun observeProfile(uid: String): Flow<UserProfile?> = flowOf(null)
    override suspend fun fetchProfileFromServer(uid: String): Result<UserProfile?> = unavailable()
    override suspend fun createProfileIfMissing(
        uid: String,
        email: String,
        displayName: String,
        authMethod: AuthMethod,
    ): Result<Unit> = unavailable()
    override suspend fun updateDisplayName(uid: String, displayName: String): Result<Unit> = unavailable()
    override suspend fun updateShowcase(uid: String, cardIds: List<String>): Result<Unit> = unavailable()
    override suspend fun setRole(uid: String, role: Role): Result<Unit> = unavailable()
    override suspend fun updateTutorialProgress(uid: String, progress: AccountTutorialProgress): Result<Unit> = unavailable()
    override suspend fun adjustWallet(uid: String, billets: Int, statuettes: Int): Result<Unit> = unavailable()
    override suspend fun updatePackRefill(uid: String, anchorMs: Long): Result<Unit> = unavailable()
    override suspend fun listUsers(afterCursor: UserCursor?): Result<UserPage> = unavailable()
    override suspend fun deleteProfile(uid: String): Result<Unit> = unavailable()

    // --- Collection distante ---
    override suspend fun fetchAllCards(uid: String): Result<List<RemoteCard>> = unavailable()
    override fun observeCardChanges(uid: String): Flow<List<RemoteCard>> = emptyFlow()
    override suspend fun pushCards(uid: String, sessionId: String, cards: List<OwnedCard>): Result<Unit> = unavailable()
    override suspend fun deleteAllCards(uid: String): Result<Unit> = unavailable()
}
