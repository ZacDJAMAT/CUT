package com.saturne.cut.data.account

import com.saturne.cut.domain.account.AccountErrorKind
import com.saturne.cut.domain.account.AccountException
import com.saturne.cut.domain.account.AccountTutorialProgress
import com.saturne.cut.domain.account.AuthMethod
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.UserCursor
import com.saturne.cut.domain.account.UserPage
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.account.ProfileStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Profils refusés par le serveur, comme Firestore : l'écriture locale est annulée et le profil observé
 * réémet null à chaque refus. Sans garde, chaque émission relancerait la création (boucle serrée).
 */
private class RefusingProfiles : ProfileStore {
    val profile = MutableSharedFlow<UserProfile?>(replay = 1, extraBufferCapacity = 64)
    var createCalls = 0
    override fun observeProfile(uid: String): Flow<UserProfile?> = profile
    override suspend fun fetchProfileFromServer(uid: String): Result<UserProfile?> = Result.success(null)
    override suspend fun createProfileIfMissing(
        uid: String,
        email: String,
        displayName: String,
        authMethod: AuthMethod,
    ): Result<Unit> {
        createCalls++
        // Annulation de l'écriture locale refusée : le profil redevient absent
        profile.tryEmit(null)
        return Result.failure(AccountException(AccountErrorKind.PERMISSION_DENIED))
    }
    override suspend fun updateDisplayName(uid: String, displayName: String) = Result.success(Unit)
    override suspend fun updateShowcase(uid: String, cardIds: List<String>) = Result.success(Unit)
    override suspend fun adjustWallet(uid: String, billets: Int, statuettes: Int) = Result.success(Unit)
    override suspend fun updatePackRefill(uid: String, anchorMs: Long) = Result.success(Unit)
    override suspend fun setRole(uid: String, role: Role) = Result.success(Unit)
    override suspend fun updateTutorialProgress(uid: String, progress: AccountTutorialProgress) = Result.success(Unit)
    override suspend fun listUsers(afterCursor: UserCursor?) = Result.success(UserPage(emptyList(), null))
    override suspend fun deleteProfile(uid: String) = Result.success(Unit)
}

class ProfileRepairLoopTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val auth = FakeAuth()
    private val profiles = RefusingProfiles()

    private val repository = SessionRepository(
        accountsAvailable = true,
        auth = auth, profiles = profiles, remoteCollection = FakeRemote(),
        localCollection = FakeLocal(), ownership = FakeOwnership(), scope = scope,
    )

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun `un profil refuse par le serveur n'est tente qu'une fois par session`() = runBlocking {
        profiles.profile.tryEmit(null)

        assertTrue(repository.signInWithGoogle(auth.googleToken("ana@gmail.com", name = "Ana")).isSuccess)
        // Nouvelles émissions du profil absent (autres annulations, reconnexion du flux) : aucune relance
        repeat(5) { profiles.profile.emit(null) }

        assertEquals(1, profiles.createCalls)
        assertTrue(repository.state.value is SessionState.SignedIn)
    }
}
