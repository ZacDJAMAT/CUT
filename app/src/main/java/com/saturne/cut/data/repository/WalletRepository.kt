package com.saturne.cut.data.repository

import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.gacha.model.PackOwner
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.InsufficientFundsException
import com.saturne.cut.domain.wallet.LocalWalletStore
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.domain.wallet.WalletOwnerChangedException
import com.saturne.cut.domain.wallet.WalletRules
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

    /**
     * Dépense d'un achat de [owner] (`PackOwner`) : refusée avec [WalletOwnerChangedException] si la session a changé,
     * et rendue dès que le débit est appliqué sur l'appareil (l'accusé du serveur n'est pas attendu).
     */
    suspend fun spendFor(owner: String, currency: Currency, amount: Int): Result<Unit> {
        require(amount >= 0) { "Une dépense est positive ou nulle : $amount" }
        return change(currency, -amount, Purchase(owner))
    }

    /** Gain lié à un achat de [owner] (remboursement, doublons) : mêmes garanties que [spendFor]. */
    suspend fun creditFor(owner: String, currency: Currency, amount: Int): Result<Unit> {
        require(amount >= 0) { "Un gain est positif ou nul : $amount" }
        return change(currency, amount, Purchase(owner))
    }

    /** Écriture liée à un achat : propriétaire attendu, sans attente du serveur. */
    private class Purchase(val owner: String)

    /**
     * Fixe le solde de [currency] à [amount] (ramené entre 0 et le plafond) : outil de test réservé aux administrateurs.
     * La variation est calculée sous le même verrou que les autres écritures, pour ne pas écraser un gain ou une dépense en cours.
     */
    suspend fun setBalance(currency: Currency, amount: Int): Result<Unit> = mutex.withLock {
        val target = amount.coerceIn(0, WalletRules.MAX_BALANCE)
        apply(currency, target - walletOf(session.value)[currency], purchase = null)
    }

    private suspend fun change(currency: Currency, delta: Int, purchase: Purchase? = null): Result<Unit> =
        mutex.withLock { apply(currency, delta, purchase) }

    /** À appeler verrou pris : lecture, vérification et écriture d'une variation. */
    private suspend fun apply(currency: Currency, delta: Int, purchase: Purchase?): Result<Unit> {
        val state = session.value
        if (purchase != null && ownerOf(state) != purchase.owner) {
            return Result.failure(WalletOwnerChangedException(purchase.owner))
        }
        val current = walletOf(state)
        if (delta < 0 && !current.canAfford(currency, -delta)) {
            return Result.failure(InsufficientFundsException(currency, -delta - current[currency]))
        }
        // Le gain est écrêté au plafond : on n'écrit que la variation réellement appliquée
        val applied = current.with(currency, current[currency] + delta)[currency] - current[currency]
        if (applied == 0) return Result.success(Unit)
        val billets = if (currency == Currency.BILLET) applied else 0
        val statuettes = if (currency == Currency.STATUETTE) applied else 0
        return if (state is SessionState.SignedIn) {
            if (purchase != null) {
                profiles.adjustWalletLocally(state.user.uid, billets, statuettes)
            } else {
                profiles.adjustWallet(state.user.uid, billets, statuettes)
            }
        } else {
            runCatching { local.adjust(billets, statuettes) }
        }
    }

    private fun ownerOf(state: SessionState): String =
        if (state is SessionState.SignedIn) PackOwner.account(state.user.uid) else PackOwner.GUEST

    private fun walletOf(state: SessionState): Wallet = when (state) {
        is SessionState.SignedIn -> state.profile?.wallet ?: Wallet.EMPTY
        else -> local.wallet.value
    }
}
