package com.saturne.cut.data.repository

import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.InsufficientFundsException
import com.saturne.cut.domain.wallet.LocalWalletStore
import com.saturne.cut.domain.wallet.Wallet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Portefeuille du joueur : celui de son compte (champs du profil, lus en temps réel) ou, sans compte, celui de l'appareil.
 * Seul point d'entrée des gains et des dépenses : le solde ne descend jamais sous zéro et ne dépasse jamais le plafond.
 *
 * Un compte dont le profil n'est pas encore lu a un portefeuille vide : toute dépense y est refusée.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WalletRepository(
    private val session: StateFlow<SessionState>,
    private val profiles: ProfileStore,
    private val local: LocalWalletStore,
    scope: CoroutineScope,
) {
    /** Les soldes à afficher, mis à jour à chaque écriture (le cache du compte applique la sienne tout de suite). */
    val wallet: StateFlow<Wallet> = session
        .flatMapLatest { state ->
            if (state is SessionState.SignedIn) flowOf(state.profile?.wallet ?: Wallet.EMPTY) else local.wallet
        }
        .stateIn(scope, SharingStarted.Eagerly, walletOf(session.value))

    /** Lecture, vérification et écriture à la suite : deux dépenses simultanées ne passent pas sur le même solde. */
    private val mutex = Mutex()

    /** Ajoute [amount] à [currency] ; le gain s'arrête au plafond (voir [com.saturne.cut.domain.wallet.WalletRules]). */
    suspend fun credit(currency: Currency, amount: Int): Result<Unit> {
        require(amount >= 0) { "Un gain est positif ou nul : $amount" }
        return change(currency, amount)
    }

    /** Retire [amount] à [currency] ; échoue avec [InsufficientFundsException] si le solde ne suffit pas. */
    suspend fun spend(currency: Currency, amount: Int): Result<Unit> {
        require(amount >= 0) { "Une dépense est positive ou nulle : $amount" }
        return change(currency, -amount)
    }

    private suspend fun change(currency: Currency, delta: Int): Result<Unit> = mutex.withLock {
        val state = session.value
        val current = walletOf(state)
        if (delta < 0 && !current.canAfford(currency, -delta)) {
            return Result.failure(InsufficientFundsException(currency, -delta - current[currency]))
        }
        // Le gain est écrêté au plafond : on n'écrit que la variation réellement appliquée
        val applied = current.with(currency, current[currency] + delta)[currency] - current[currency]
        if (applied == 0) return Result.success(Unit)
        val billets = if (currency == Currency.BILLET) applied else 0
        val statuettes = if (currency == Currency.STATUETTE) applied else 0
        if (state is SessionState.SignedIn) {
            profiles.adjustWallet(state.user.uid, billets, statuettes)
        } else {
            runCatching { local.adjust(billets, statuettes) }
        }
    }

    private fun walletOf(state: SessionState): Wallet = when (state) {
        is SessionState.SignedIn -> state.profile?.wallet ?: Wallet.EMPTY
        else -> local.wallet.value
    }
}
