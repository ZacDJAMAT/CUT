package com.saturne.cut.data.repository

import com.saturne.cut.data.account.FakeProfiles
import com.saturne.cut.domain.account.AuthUser
import com.saturne.cut.domain.account.Role
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.account.UserProfile
import com.saturne.cut.domain.battle.online.StakeStore
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.InsufficientFundsException
import com.saturne.cut.domain.wallet.LocalWalletStore
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.domain.wallet.WalletOwnerChangedException
import com.saturne.cut.domain.wallet.WalletRules
import kotlinx.coroutines.CoroutineScope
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

/** Portefeuille de l'appareil en mémoire, mêmes bornes que celui des préférences. */
private class FakeLocalWallet : LocalWalletStore {
    private val state = MutableStateFlow(Wallet.EMPTY)
    override val wallet: StateFlow<Wallet> = state
    override suspend fun adjust(billets: Int, statuettes: Int) {
        state.value = state.value
            .with(Currency.BILLET, state.value.billets + billets)
            .with(Currency.STATUETTE, state.value.statuettes + statuettes)
    }
}

class WalletRepositoryTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val profiles = FakeProfiles()
    private val local = FakeLocalWallet()
    private val session = MutableStateFlow<SessionState>(SessionState.Guest)
    private val repository = WalletRepository(session, profiles, local, scope)

    @After
    fun tearDown() = scope.cancel()

    private fun signIn(wallet: Wallet?) {
        val user = AuthUser("uid-a", "a@cut.fr")
        session.value = SessionState.SignedIn(
            user,
            wallet?.let { UserProfile("uid-a", "Joe", "a@cut.fr", Role.PLAYER, null, null, wallet = it) },
        )
    }

    @Test fun sansCompte_leSoldeEstCeluiDeLAppareil() = runBlocking {
        assertEquals(Wallet.EMPTY, repository.wallet.value)
        assertTrue(repository.credit(Currency.BILLET, 40).isSuccess)
        assertEquals(Wallet(billets = 40), repository.wallet.value)
        assertTrue(profiles.walletChanges.isEmpty())
    }

    @Test fun avecCompte_leSoldeEstCeluiDuProfil_etLesEcrituresVontAuCompte() = runBlocking {
        signIn(Wallet(billets = 10, statuettes = 2))
        assertEquals(Wallet(10, 2), repository.wallet.value)
        assertTrue(repository.credit(Currency.STATUETTE, 3).isSuccess)
        assertTrue(repository.spend(Currency.BILLET, 4).isSuccess)
        assertEquals(listOf(Triple("uid-a", 0, 3), Triple("uid-a", -4, 0)), profiles.walletChanges)
        // Rien n'est écrit sur l'appareil quand un compte est connecté
        assertEquals(Wallet.EMPTY, local.wallet.value)
    }

    @Test fun uneDepenseAuDessusDuSolde_estRefusee_sansEcriture() = runBlocking {
        signIn(Wallet(billets = 5, statuettes = 0))
        val error = repository.spend(Currency.BILLET, 8).exceptionOrNull()
        assertTrue(error is InsufficientFundsException)
        assertEquals(3, (error as InsufficientFundsException).missing)
        assertEquals(Currency.BILLET, error.currency)
        assertTrue(profiles.walletChanges.isEmpty())
    }

    @Test fun depenserExactementLeSolde_estPermis() = runBlocking {
        signIn(Wallet(billets = 5, statuettes = 0))
        assertTrue(repository.spend(Currency.BILLET, 5).isSuccess)
        assertEquals(listOf(Triple("uid-a", -5, 0)), profiles.walletChanges)
    }

    @Test fun profilPasEncoreLu_toutEstRefuseSurLesDepenses() = runBlocking {
        signIn(null)
        assertEquals(Wallet.EMPTY, repository.wallet.value)
        assertTrue(repository.spend(Currency.STATUETTE, 1).exceptionOrNull() is InsufficientFundsException)
    }

    @Test fun unGainEstEcreteAuPlafond_etSeulLaVariationReelleEstEcrite() = runBlocking {
        signIn(Wallet(billets = WalletRules.MAX_BALANCE - 2, statuettes = 0))
        assertTrue(repository.credit(Currency.BILLET, 50).isSuccess)
        assertEquals(listOf(Triple("uid-a", 2, 0)), profiles.walletChanges)
    }

    @Test fun auPlafond_unGainNEcritRien() = runBlocking {
        signIn(Wallet(billets = WalletRules.MAX_BALANCE, statuettes = 0))
        assertTrue(repository.credit(Currency.BILLET, 10).isSuccess)
        assertTrue(profiles.walletChanges.isEmpty())
    }

    @Test fun uneEcritureRefusee_remonteLEchec() = runBlocking {
        signIn(Wallet(billets = 5, statuettes = 0))
        profiles.walletWriteFails = true
        assertTrue(repository.spend(Currency.BILLET, 1).isFailure)
    }

    @Test fun unMontantNul_neFaitRien() = runBlocking {
        signIn(Wallet(billets = 5, statuettes = 0))
        assertTrue(repository.credit(Currency.BILLET, 0).isSuccess)
        assertTrue(repository.spend(Currency.BILLET, 0).isSuccess)
        assertTrue(profiles.walletChanges.isEmpty())
    }

    @Test fun fixerLeSolde_ecritLaVariation_aLaHausseEtALaBaisse() = runBlocking {
        signIn(Wallet(billets = 10, statuettes = 4))
        assertTrue(repository.setBalance(Currency.BILLET, 250).isSuccess)
        assertTrue(repository.setBalance(Currency.STATUETTE, 1).isSuccess)
        assertEquals(listOf(Triple("uid-a", 240, 0), Triple("uid-a", 0, -3)), profiles.walletChanges)
    }

    @Test fun fixerLeSolde_estBorneEntreZeroEtLePlafond() = runBlocking {
        signIn(Wallet(billets = 10, statuettes = 0))
        repository.setBalance(Currency.BILLET, WalletRules.MAX_BALANCE + 500)
        repository.setBalance(Currency.STATUETTE, -5)
        assertEquals(listOf(Triple("uid-a", WalletRules.MAX_BALANCE - 10, 0)), profiles.walletChanges)
    }

    @Test fun fixerLeSolde_sansCompte_ecritSurLAppareil() = runBlocking {
        assertTrue(repository.setBalance(Currency.BILLET, 70).isSuccess)
        assertEquals(Wallet(billets = 70), repository.wallet.value)
    }

    @Test fun fixerLeSolde_aLaMemeValeur_neFaitRien() = runBlocking {
        signIn(Wallet(billets = 10, statuettes = 0))
        assertTrue(repository.setBalance(Currency.BILLET, 10).isSuccess)
        assertTrue(profiles.walletChanges.isEmpty())
    }

    @Test fun lePortefeuilleSuitLeChangementDeCompte() = runBlocking {
        repository.credit(Currency.BILLET, 9)
        signIn(Wallet(billets = 1, statuettes = 1))
        assertEquals(Wallet(1, 1), repository.wallet.value)
        session.value = SessionState.Guest
        assertEquals(Wallet(billets = 9), repository.wallet.value)
    }

    @Test fun achat_duCompteAttendu_ecritSansAttendreLeServeur() = runBlocking {
        signIn(Wallet(billets = 1_500, statuettes = 0))
        assertTrue(repository.spendFor("uid:uid-a", Currency.BILLET, 1_000).isSuccess)
        assertTrue(repository.creditFor("uid:uid-a", Currency.BILLET, 50).isSuccess)
        assertEquals(listOf(Triple("uid-a", -1_000, 0), Triple("uid-a", 50, 0)), profiles.localWalletChanges)
        // Les autres écritures gardent l'attente bornée de l'accusé
        repository.credit(Currency.BILLET, 1)
        assertEquals(2, profiles.localWalletChanges.size)
        assertEquals(3, profiles.walletChanges.size)
    }

    @Test fun achat_dUnAutreProprietaire_estRefuseSansRienEcrire() = runBlocking {
        repository.credit(Currency.BILLET, 2_000)
        signIn(Wallet(billets = 5_000, statuettes = 0))
        // Achat lancé en invité, session passée au compte entre-temps
        val spent = repository.spendFor("guest", Currency.BILLET, 1_000)
        assertTrue(spent.exceptionOrNull() is WalletOwnerChangedException)
        assertTrue(repository.creditFor("guest", Currency.BILLET, 1_000).exceptionOrNull() is WalletOwnerChangedException)
        assertTrue(profiles.walletChanges.isEmpty())
        session.value = SessionState.Guest
        assertEquals(Wallet(billets = 2_000), repository.wallet.value)
    }

    @Test fun achat_enInvite_debiteLAppareil() = runBlocking {
        repository.credit(Currency.BILLET, 1_200)
        assertTrue(repository.spendFor("guest", Currency.BILLET, 1_000).isSuccess)
        assertEquals(Wallet(billets = 200), repository.wallet.value)
        assertTrue(repository.spendFor("guest", Currency.BILLET, 1_000).exceptionOrNull() is InsufficientFundsException)
    }

    /** Reçus de mise en mémoire : codes non réglés et règlements demandés. */
    private class FakeStakes(val open: MutableList<String>) : StakeStore {
        val synced = mutableListOf<String>()
        override suspend fun sync(code: String): Result<Unit> {
            synced += code
            open -= code
            return Result.success(Unit)
        }
        override suspend fun unsettled(): Result<List<String>> = Result.success(open.toList())
    }

    @Test fun rattrapage_chaqueMiseNonRegleeEstRelue_puisPlusRien() = runBlocking {
        val stakes = FakeStakes(mutableListOf("ABC234", "XYZ789"))
        val withStakes = WalletRepository(session, profiles, local, scope, stakes)
        assertTrue(withStakes.settleStakes().isSuccess)
        assertEquals(listOf("ABC234", "XYZ789"), stakes.synced)
        assertTrue(withStakes.settleStakes().isSuccess)
        assertEquals(2, stakes.synced.size)
        assertTrue(withStakes.syncStake("KLM456").isSuccess)
        assertEquals("KLM456", stakes.synced.last())
    }

    @Test fun rattrapage_leMatchGardePourLaRepriseEstRegleAussi_sansDoublon() = runBlocking {
        val stakes = FakeStakes(mutableListOf("ABC234"))
        val withStakes = WalletRepository(session, profiles, local, scope, stakes)
        assertTrue(withStakes.settleStakes(extra = listOf("ABC234", "SAV567")).isSuccess)
        assertEquals(listOf("ABC234", "SAV567"), stakes.synced)
    }

    @Test fun billetsCharges_attendLeProfil_nullSIlNArrivePas() = runBlocking {
        signIn(wallet = null)
        assertEquals(null, repository.loadedBillets(timeoutMillis = 50))
        signIn(Wallet(billets = 120))
        assertEquals(120, repository.loadedBillets(timeoutMillis = 50))
        session.value = SessionState.Guest
        assertEquals(0, repository.loadedBillets(timeoutMillis = 50))
    }

    @Test fun sansMagasinDeMises_rienAFaire() = runBlocking {
        assertTrue(repository.settleStakes().isSuccess)
        assertTrue(repository.syncStake("ABC234").isSuccess)
    }
}
