package com.saturne.cut.data.repository

import com.saturne.cut.domain.account.ProfileStore
import com.saturne.cut.domain.account.SessionState
import com.saturne.cut.domain.battle.online.StakeStore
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Portefeuille du joueur : celui de son compte (champs du profil, lus en temps réel) ou, sans compte, celui de l'appareil.
 * Seul point d'entrée des gains et des dépenses : le solde ne descend jamais sous zéro et ne dépasse jamais le plafond.
 *
 * Un compte dont le profil n'est pas encore lu a un portefeuille vide : toute dépense y est refusée.
 *
 * [stakes] : mises des matchs en ligne publics (Clap!), null sans Firebase. Chaque règlement est une transaction qui
 * écrit le reçu et le solde ensemble : il passe donc à côté du verrou des autres écritures, le serveur les ordonne.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WalletRepository(
    private val session: StateFlow<SessionState>,
    private val profiles: ProfileStore,
    private val local: LocalWalletStore,
    scope: CoroutineScope,
    private val stakes: StakeStore? = null,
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

    /**
     * Billets du compte une fois son profil lu (au plus [timeoutMillis]) : le portefeuille vide d'un profil pas encore lu
     * ne compte pas. Null si le profil n'arrive pas à temps ; sans compte, le solde de l'appareil.
     */
    suspend fun loadedBillets(timeoutMillis: Long): Int? = withTimeoutOrNull(timeoutMillis) {
        walletOf(session.first { it !is SessionState.SignedIn || it.profile != null }).billets
    }

    /**
     * Amène la mise du match [code] à l'état du match : billets engagés payés d'avance pendant la partie, gain ou perte
     * à la fin, avance rendue d'un match expiré sans fin. Idempotent ; sans compte connecté, rien n'est écrit.
     */
    suspend fun syncStake(code: String): Result<Unit> {
        // Le compte est celui de la connexion Firebase, lu par le magasin (sans compte : échec sans effet)
        return stakes?.sync(code) ?: Result.success(Unit)
    }

    /**
     * Rattrapage (lancement de l'app, connexion, ouverture du salon) : chaque mise pas encore réglée est relue et réglée si
     * son match est fini ou a expiré, plus les matchs [extra] (celui gardé pour la reprise, qui peut n'avoir encore aucun
     * reçu). Une mise d'un match encore en cours reste ouverte. Chaque échec est laissé au prochain essai. Rend les
     * matchs réglés sans erreur (le reçu suit alors le match).
     */
    suspend fun settleStakes(extra: Collection<String> = emptyList()): Result<Set<String>> {
        val store = stakes ?: return Result.success(emptySet())
        val open = store.unsettled()
        val synced = (open.getOrDefault(emptyList()) + extra).distinct().filter { store.sync(it).isSuccess }.toSet()
        return open.map { synced }
    }

    private fun ownerOf(state: SessionState): String =
        if (state is SessionState.SignedIn) PackOwner.account(state.user.uid) else PackOwner.GUEST

    private fun walletOf(state: SessionState): Wallet = when (state) {
        is SessionState.SignedIn -> state.profile?.wallet ?: Wallet.EMPTY
        else -> local.wallet.value
    }
}
