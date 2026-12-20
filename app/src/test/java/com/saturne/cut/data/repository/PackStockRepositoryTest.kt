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
import com.saturne.cut.domain.gacha.model.StockReading
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
        assertEquals(1, repository.consume())
        val anchor = now - PackRefill.FULL_WINDOW_MS + PackRefill.REFILL_INTERVAL_MS
        assertEquals(mapOf(PackOwner.GUEST to anchor), local.state.value)
        assertEquals(PackStock.Limited(4, now + PackRefill.REFILL_INTERVAL_MS), repository.stockNow())
        assertEquals(StockSource(PackOwner.GUEST, RefillSource.Anchored(anchor)), repository.source.value)
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun invite_stockVide_ouvertureRefusee_sansEcriture() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now)
        assertEquals(0, repository.consume())
        assertEquals(now, local.state.value[PackOwner.GUEST])
    }

    @Test fun invite_laRechargeSuitLHeure() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now)
        now += PackRefill.REFILL_INTERVAL_MS
        assertEquals(1, available())
        assertEquals(1, repository.consume())
        assertEquals(0, repository.consume())
    }

    @Test fun compte_lAncreDuProfilFaitFoi_etLEcritureVaAuCompte() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now)
        val anchor = now - 3 * PackRefill.REFILL_INTERVAL_MS
        signIn(anchorMs = anchor)
        assertEquals(3, available())
        assertEquals(1, repository.consume())
        assertEquals(listOf("uid-a" to anchor + PackRefill.REFILL_INTERVAL_MS), profiles.packRefills)
        // Le stock invité n'est pas touché par un compte, ni repris par lui
        assertEquals(now, local.state.value[PackOwner.GUEST])
    }

    @Test fun compte_deuxOuverturesAvantLeRetourDuProfil_neRepartentPasDeLaMemeAncre() = runBlocking {
        signIn(anchorMs = now - 2 * PackRefill.REFILL_INTERVAL_MS)
        assertEquals(1, repository.consume())
        assertEquals(1, repository.consume())
        assertEquals(0, repository.consume())
        assertEquals(2, profiles.packRefills.size)
        assertEquals(PackStock.Limited(0, now + PackRefill.REFILL_INTERVAL_MS), repository.stockNow())
    }

    @Test fun compte_ecritureRefuseeParLeServeur_lePackEstQuandMemeCompte() = runBlocking {
        signIn(anchorMs = now - PackRefill.REFILL_INTERVAL_MS)
        profiles.packRefillWriteFails = true
        assertEquals(1, repository.consume())
        // Le profil n'a pas bougé : l'ancre retenue sur l'appareil empêche un pack illimité
        assertEquals(0, available())
        assertEquals(0, repository.consume())
    }

    @Test fun compte_profilPasEncoreLu_sansAncreRetenue_stockInconnu_toutEstRefuse() = runBlocking {
        signIn(profileRead = false)
        assertEquals(PackStock.Unknown, repository.stockNow())
        assertEquals(StockSource(account, RefillSource.Unknown), repository.source.value)
        assertEquals(0, repository.consume())
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun compte_profilDevenuIllisible_lAncreRetenueDuProfilPermetDeJouer() = runBlocking {
        val anchor = now - 2 * PackRefill.REFILL_INTERVAL_MS
        signIn(anchorMs = anchor)
        assertEquals(anchor, local.state.value[account])
        signIn(profileRead = false)
        assertEquals(2, available())
        assertEquals(1, repository.consume())
    }

    @Test fun compte_uneAncreDuProfilPlusAncienneQueCelleRetenue_nEcrasePasLaRetenue() = runBlocking {
        local.state.value = mapOf(account to now)
        signIn(anchorMs = now - PackRefill.FULL_WINDOW_MS)
        assertEquals(now, local.state.value[account])
        assertEquals(0, available())
    }

    @Test fun testeurEtAdmin_stockLocalQuiDiminue_sansEcritureDuProfil() = runBlocking {
        listOf(Role.TESTER, Role.ADMIN).forEach { role ->
            local.state.value = emptyMap()
            signIn(role, anchorMs = null)
            assertEquals(PackRefill.MAX_STOCK, available())
            repeat(PackRefill.MAX_STOCK) { assertEquals(1, repository.consume()) }
            assertEquals(0, repository.consume())
            assertEquals(0, available())
            assertEquals(now, local.state.value[account])
        }
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun testeur_lAncreDuProfilNeCompteJamais() = runBlocking {
        signIn(Role.TESTER, anchorMs = now)
        assertEquals(PackRefill.MAX_STOCK, available())
        assertEquals(null, local.state.value[account])
    }

    @Test fun testeurEtAdmin_refillFull_remetLeStockAuMaximum_sansEcriture() = runBlocking {
        listOf(Role.TESTER, Role.ADMIN).forEach { role ->
            local.state.value = emptyMap()
            signIn(role)
            assertEquals(3, repository.consume(3))
            assertEquals(2, available())
            assertTrue(repository.refillFull())
            assertEquals(now - PackRefill.FULL_WINDOW_MS, local.state.value[account])
            assertEquals(PackStock.Limited(PackRefill.MAX_STOCK, null), repository.stockNow())
            assertEquals(PackRefill.MAX_STOCK, repository.consume(PackRefill.MAX_STOCK))
        }
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun refillFull_refuseAuJoueurALInviteEtSansProfil() = runBlocking {
        assertEquals(false, repository.refillFull())
        signIn(Role.PLAYER, anchorMs = now)
        assertEquals(false, repository.refillFull())
        assertEquals(0, available())
        signIn(Role.TESTER, profileRead = false)
        assertEquals(false, repository.refillFull())
        // L'ancre retenue du joueur n'a pas bougé
        assertEquals(now, local.state.value[account])
        assertTrue(profiles.packRefills.isEmpty())
    }

    @Test fun joueurEnBuildDebug_resteLimite() = runBlocking {
        val debugRepository = PackStockRepository(session, profiles, local, debuggableBuild = true, clock = { now }, scope = scope)
        signIn(anchorMs = now)
        assertEquals(0, debugRepository.consume())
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

    @Test fun plusieursPacks_uneSeuleEcritureDAncre_avanceeDAutantDIntervalles() = runBlocking {
        val anchor = now - 4 * PackRefill.REFILL_INTERVAL_MS
        signIn(anchorMs = anchor)
        assertEquals(3, repository.consume(3))
        assertEquals(listOf("uid-a" to anchor + 3 * PackRefill.REFILL_INTERVAL_MS), profiles.packRefills)
        assertEquals(1, available())
    }

    @Test fun plusieursPacks_stockInsuffisant_seulementCeQuIlCouvre() = runBlocking {
        local.state.value = mapOf(PackOwner.GUEST to now - 2 * PackRefill.REFILL_INTERVAL_MS)
        assertEquals(2, repository.consume(5))
        assertEquals(now, local.state.value[PackOwner.GUEST])
        assertEquals(0, repository.consume(3))
    }

    @Test fun plusieursPacks_stockInconnu_rien() = runBlocking {
        signIn(profileRead = false)
        assertEquals(0, repository.consume(3))
    }

    @Test fun appelsSimultanes_jamaisPlusQueLeStock() = runBlocking {
        val concurrent = PackStockRepository(session, profiles, local, debuggableBuild = false, clock = { now }, scope = scope)
        val taken = (1..20).map { async(Dispatchers.Default) { concurrent.consume(3) } }.awaitAll().sum()
        assertEquals(PackRefill.MAX_STOCK, taken)
        assertEquals(0, available())
    }

    @Test fun stockUpdates_suitLesOuverturesEtLeProprietaire() = runBlocking {
        val readings = mutableListOf<StockReading>()
        val watcher = scope.launch { repository.stockUpdates.collect { readings += it } }
        assertEquals(PackStock.Limited(PackRefill.MAX_STOCK, null), readings.last().stock)
        repository.consume(2)
        assertEquals(3, (readings.last().stock as PackStock.Limited).available)
        assertEquals(PackOwner.GUEST, readings.last().source.owner)
        signIn(Role.ADMIN)
        assertEquals(StockReading(StockSource(account, RefillSource.Anchored(null)), PackStock.Limited(PackRefill.MAX_STOCK, null)), readings.last())
        watcher.cancel()
    }
}
