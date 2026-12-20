package com.saturne.cut.domain.shop

import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.InsufficientFundsException
import com.saturne.cut.domain.wallet.WalletOwnerChangedException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext

/** Issue d'un achat de pack. */
sealed interface PurchaseOutcome<out P> {
    /** Pack payé et déjà écrit dans la collection. */
    data class Bought<P>(val pack: P) : PurchaseOutcome<P>

    /** Solde insuffisant : rien n'est tiré ni débité. */
    data class InsufficientFunds(val missing: Int) : PurchaseOutcome<Nothing>

    /** Pack pas encore en vente. */
    data object NotForSale : PurchaseOutcome<Nothing>

    /** Un achat est déjà en cours : cette confirmation est ignorée. */
    data object AlreadyBuying : PurchaseOutcome<Nothing>

    /** Le joueur a changé (connexion, déconnexion) avant l'écriture : rien n'est débité, ou le prix a été rendu. */
    data object BuyerChanged : PurchaseOutcome<Nothing>

    /** Échec du tirage, du paiement ou de l'écriture ; [charged] vrai seulement si le prix est resté débité. */
    data class Failed(val cause: Throwable, val charged: Boolean) : PurchaseOutcome<Nothing>
}

/** Ce dont un achat a besoin, fourni par les couches data et ui ; [P] est le pack tiré. */
interface PurchaseSteps<P> {
    /** Solde actuel de [currency], pour refuser tout de suite un achat hors de portée. */
    fun balance(currency: Currency): Int

    /** Propriétaire courant (compte ou invité), relu juste avant le débit. */
    fun buyer(): String

    /** Tire le pack en mémoire pour [buyer], sans rien écrire. */
    suspend fun draw(buyer: String): P

    /**
     * Débite [price] du portefeuille de [buyer], rendu dès que le débit est appliqué sur l'appareil. Échoue avec
     * [InsufficientFundsException] si le solde ne suffit plus, [WalletOwnerChangedException] si le joueur a changé.
     */
    suspend fun spend(price: ShopPrice, buyer: String): Result<Unit>

    /** Écrit le pack payé (cartes, pity, billets des doublons) ; une exception signifie que les cartes ne sont pas écrites. */
    suspend fun store(pack: P, buyer: String): P

    /** Rend [price] à [buyer] après un échec d'écriture ; échoue si le portefeuille n'est plus le sien. */
    suspend fun refund(price: ShopPrice, buyer: String): Result<Unit>
}

/**
 * Achat d'un pack : le tirage est prêt avant le débit, et les cartes sont écrites juste après, avant toute animation.
 * Une fois le prix débité, l'achat va au bout même si l'écran disparaît ; si l'écriture échoue, le prix est rendu.
 * Un seul achat à la fois : une seconde confirmation pendant le premier est ignorée.
 */
class PackPurchase<P>(private val steps: PurchaseSteps<P>) {
    private val inFlight = Mutex()

    suspend fun buy(offer: ShopOffer): PurchaseOutcome<P> {
        val price = offer.price ?: return PurchaseOutcome.NotForSale
        if (!inFlight.tryLock()) return PurchaseOutcome.AlreadyBuying
        try {
            val buyer = steps.buyer()
            val missing = price.amount - steps.balance(price.currency)
            if (missing > 0) return PurchaseOutcome.InsufficientFunds(missing)
            val pack = try {
                steps.draw(buyer)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Exception) {
                return PurchaseOutcome.Failed(error, charged = false)
            }
            // Écran fermé pendant le tirage : on s'arrête avant de débiter
            currentCoroutineContext().ensureActive()
            return withContext(NonCancellable) { payAndStore(price, pack, buyer) }
        } finally {
            inFlight.unlock()
        }
    }

    private suspend fun payAndStore(price: ShopPrice, pack: P, buyer: String): PurchaseOutcome<P> {
        if (steps.buyer() != buyer) return PurchaseOutcome.BuyerChanged
        steps.spend(price, buyer).exceptionOrNull()?.let { error ->
            return when (error) {
                is InsufficientFundsException -> PurchaseOutcome.InsufficientFunds(error.missing)
                is WalletOwnerChangedException -> PurchaseOutcome.BuyerChanged
                else -> PurchaseOutcome.Failed(error, charged = false)
            }
        }
        // Revu après le débit : les cartes d'un joueur n'entrent jamais dans la collection du suivant
        if (steps.buyer() != buyer) {
            val refund = steps.refund(price, buyer)
            return if (refund.isSuccess) {
                PurchaseOutcome.BuyerChanged
            } else {
                PurchaseOutcome.Failed(BuyerChangedAfterPayment, charged = true)
            }
        }
        return try {
            PurchaseOutcome.Bought(steps.store(pack, buyer))
        } catch (error: Exception) {
            PurchaseOutcome.Failed(error, charged = steps.refund(price, buyer).isFailure)
        }
    }

    /** Cause d'un échec quand le joueur a changé après le débit et que le prix n'a pas pu lui être rendu. */
    private object BuyerChangedAfterPayment : Exception("Le joueur a changé après le paiement")
}
