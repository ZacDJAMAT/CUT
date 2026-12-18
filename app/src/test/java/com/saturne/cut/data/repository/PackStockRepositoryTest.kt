package com.saturne.cut.data.repository

import com.saturne.cut.data.account.FakeProfiles
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.gacha.LocalPackRefillStore
import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.gacha.model.PackOwner
import com.saturne.cut.domain.gacha.model.PackStock
import com.saturne.cut.domain.gacha.model.RefillSource
import com.saturne.cut.domain.gacha.model.StockSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ancres de l'appareil en mémoire, par propriétaire. */
private class FakeLocalRefill : LocalPackRefillStore {
    val state = MutableStateFlow<Map<String, Long>>(emptyMap())
    override val anchors: StateFlow<Map<String, Long>> = state
    override suspend fun save(owner: String, anchorMs: Long) {
        state.value = state.value + (owner to anchorMs)
    }
}

class PackStockRepositoryTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val profiles = FakeProfiles()
    private val local = FakeLocalRefill()
    private val session = MutableStateFlow<SessionState>(SessionState.Guest)
    private var now = 1_800_000_000_000L
    private val repository = PackStockRepository(session, profiles, local, debuggableBuild = false, clock = { now }, scope = scope)
    private val account = PackOwner.account("uid-a")

    @After
    fun tearDown() = scope.cancel()

    private fun signIn(role: Role = Role.PLAYER, anchorMs: Long? = null, profileRead: Boolean = true) {
        val profile = UserProfile("uid-a", "Joe", "a@cut.fr", role, null, null, packsRefillAtMillis = anchorMs)
        session.value = SessionState.SignedIn(AuthUser("uid-a", "a@cut.fr"), profile.takeIf { profileRead })
    }

    private fun available() = (repository.stockNow() as PackStock.Limited).available

    @Test fun invite_stockPleinPuisChaqueOuvertureEcritSurLAppareil() = runBlocking {
        assertEquals(PackStock.Limited(PackRefill.MAX_STOCK, null), repository.stockNow())
        assertTrue(repository.consume())
        val anchor = now - PackRefill.FULL_WINDOW_MS + PackRefill.REFILL_INTERVAL_MS
        assertEquals(mapOf(PackOwner.GUEST to anchor), local.state.value)
        assertEquals(PackStock.Limited(4, now + PackRefill.REFILL_INTERVAL_MS), repository.stockNow())
        assertEquals(StockSource(PackOwner.GUEST, RefillSource.Anchored(anchor)), repository.source.value)
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun invite_stockVide_ouvertureRefusee_sansEcriture() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now)
        assertFalse(repository.consume())
        assertEquals(now, local.state.value[PackOwner.GUEST])
    }

    @Test fun invite_laRechargeSuitLHeure() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now)
        now += PackRefill.REFILL_INTERVAL_MS
        assertEquals(1, available())
        assertTrue(repository.consume())
        assertFalse(repository.consume())
    }

    @Test fun compte_lAncreDuProfilFaitFoi_etLEcritureVaAuCompte() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now)
        val anchor = now - 3 * PackRefill.REFILL_INTERVAL_MS
        signIn(anchorMs = anchor)
        assertEquals(3, available())
        assertTrue(repository.consume())
        assertEquals(listOf("uid-a" to anchor + PackRefill.REFILL_INTERVAL_MS), profiles.packRefills)
        // Le stock invité n'est pas touché par un compte, ni repris par lui
        assertEquals(now, local.state.value[PackOwner.GUEST])
    }

    @Test fun compte_deuxOuverturesAvantLeRetourDuProfil_neRepartentPasDeLaMemeAncre() = runBlocking {
        signIn(anchorMs = now - 2 * PackRefill.REFILL_INTERVAL_MS)
        assertTrue(repository.consume())
        assertTrue(repository.consume())
        assertFalse(repository.consume())
        assertEquals(2, profiles.packRefills.size)
        assertEquals(PackStock.Limited(0, now + PackRefill.REFILL_INTERVAL_MS), repository.stockNow())
    }

    @Test fun compte_ecritureRefuseeParLeServeur_lePackEstQuandMemeCompte() = runBlocking {
        signIn(anchorMs = now - PackRefill.REFILL_INTERVAL_MS)
        profiles.packRefillWriteFails = true
        assertTrue(repository.consume())
        // Le profil n'a pas bougé : l'ancre retenue sur l'appareil empêche un pack illimité
        assertEquals(0, available())
        assertFalse(repository.consume())
    }

    @Test fun compte_profilPasEncoreLu_sansAncreRetenue_stockInconnu_toutEstRefuse() = runBlocking {
        signIn(profileRead = false)
        assertEquals(PackStock.Unknown, repository.stockNow())
        assertEquals(StockSource(account, RefillSource.Unknown), repository.source.value)
        assertFalse(repository.consume())
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun compte_profilDevenuIllisible_lAncreRetenueDuProfilPermetDeJouer() = runBlocking {
        val anchor = now - 2 * PackRefill.REFILL_INTERVAL_MS
        signIn(anchorMs = anchor)
        assertEquals(anchor, local.state.value[account])
        signIn(profileRead = false)
        assertEquals(2, available())
        assertTrue(repository.consume())
    }

    @Test fun compte_uneAncreDuProfilPlusAncienneQueCelleRetenue_nEcrasePasLaRetenue() = runBlocking {
        local.state.value = mapOf(account to now)
        signIn(anchorMs = now - PackRefill.FULL_WINDOW_MS)
        assertEquals(now, local.state.value[account])
        assertEquals(0, available())
    }

    @Test fun testeurEtAdmin_illimites_sansEcriture() = runBlocking {
        listOf(Role.TESTER, Role.ADMIN).forEach { role ->
            signIn(role, anchorMs = now)
            assertEquals(PackStock.Unlimited, repository.stockNow())
            repeat(10) { assertTrue(repository.consume()) }
        }
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun joueurEnBuildDebug_resteLimite() = runBlocking {
        val debugRepository = PackStockRepository(session, profiles, local, debuggableBuild = true, clock = { now }, scope = scope)
        signIn(anchorMs = now)
        assertFalse(debugRepository.consume())
    }

    @Test fun laSourceSuitLeChangementDeCompte_etDistingueLesProprietaires() {
        signIn(anchorMs = null)
        assertEquals(StockSource(account, RefillSource.Anchored(null)), repository.source.value)
        session.value = SessionState.Guest
        // Même stock plein, autre propriétaire : la source change
        assertEquals(StockSource(PackOwner.GUEST, RefillSource.Anchored(null)), repository.source.value)
        session.value = SessionState.Unavailable
        assertEquals(PackOwner.GUEST, repository.source.value.owner)
    }
}
