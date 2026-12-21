package com.saturne.cut.domain.shop

import com.saturne.cut.domain.gacha.PackFamily
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.wallet.Currency
import com.saturne.cut.domain.wallet.InsufficientFundsException
import com.saturne.cut.domain.wallet.WalletOwnerChangedException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PackPurchaseTest {
    /** Standard Films : 500 billets. */
    private val standard = PurchaseOrder(PackTier.STANDARD, PackFamily.MOVIES, quantity = 1)
    private val price = 500

    /** Portefeuille et collection en mémoire ; [log] garde l'ordre des étapes. */
    private class FakeSteps(var billets: Int) : PurchaseSteps<String> {
        val log = mutableListOf<String>()
        val orders = mutableListOf<PurchaseOrder>()
        val spent = mutableListOf<Int>()
        val refunded = mutableListOf<Int>()
        val stored = mutableListOf<String>()
        var owner = "guest"
        var drawGate: CompletableDeferred<Unit>? = null
        var drawError: Exception? = null
        var spendError: Exception? = null
        var storeError: Exception? = null
        var refundFails = false
        var onSpend: () -> Unit = {}
        var afterSpend: () -> Unit = {}
        /** Propriétaire du portefeuille : il suit [owner], sauf si un test le fige. */
        var walletOwner: String? = null

        override fun balance(currency: Currency) = billets
        override fun buyer() = owner
        override suspend fun draw(buyer: String, order: PurchaseOrder): String {
            log += "draw"
            orders += order
            drawGate?.await()
            drawError?.let { throw it }
            return "pack-$buyer"
        }
        override suspend fun spend(price: ShopPrice, buyer: String): Result<Unit> {
            log += "spend"
            spent += price.amount
            onSpend()
            spendError?.let { return Result.failure(it) }
            if ((walletOwner ?: owner) != buyer) return Result.failure(WalletOwnerChangedException(buyer))
            if (billets < price.amount) return Result.failure(InsufficientFundsException(price.currency, price.amount - billets))
            billets -= price.amount
            afterSpend()
            return Result.success(Unit)
        }
        override suspend fun store(pack: String, buyer: String): String {
            log += "store"
            storeError?.let { throw it }
            stored += pack
            return pack
        }
        override suspend fun refund(price: ShopPrice, buyer: String): Result<Unit> {
            log += "refund"
            refunded += price.amount
            if (refundFails) return Result.failure(IllegalStateException("hors ligne"))
            if ((walletOwner ?: owner) != buyer) return Result.failure(WalletOwnerChangedException(buyer))
            billets += price.amount
            return Result.success(Unit)
        }
    }

    @Test fun `achat reussi tire puis debite puis ecrit le pack`() = runTest {
        val steps = FakeSteps(billets = 1_500)
        val outcome = PackPurchase(steps).buy(standard)
        assertEquals(PurchaseOutcome.Bought("pack-guest"), outcome)
        assertEquals(listOf("draw", "spend", "store"), steps.log)
        assertEquals(1_000, steps.billets)
        assertEquals(listOf("pack-guest"), steps.stored)
    }

    @Test fun `solde insuffisant rien n'est tire ni debite et le manque est donne`() = runTest {
        val steps = FakeSteps(billets = 400)
        assertEquals(PurchaseOutcome.InsufficientFunds(price - 400), PackPurchase(steps).buy(standard))
        assertTrue(steps.log.isEmpty())
        assertEquals(400, steps.billets)
    }

    @Test fun `solde juste suffisant`() = runTest {
        val steps = FakeSteps(billets = price)
        assertTrue(PackPurchase(steps).buy(standard) is PurchaseOutcome.Bought)
        assertEquals(0, steps.billets)
    }

    @Test fun `plusieurs packs un seul debit du total et un seul tirage du lot`() = runTest {
        val steps = FakeSteps(billets = 4_000)
        val order = standard.copy(tier = PackTier.GOLD, quantity = 3) // 3 x 1 200
        assertTrue(PackPurchase(steps).buy(order) is PurchaseOutcome.Bought)
        assertEquals(listOf("draw", "spend", "store"), steps.log)
        assertEquals(listOf(3_600), steps.spent)
        assertEquals(listOf(order), steps.orders)
    }

    @Test fun `cinq packs au prix exact du total`() = runTest {
        val steps = FakeSteps(billets = 2_500)
        assertTrue(PackPurchase(steps).buy(standard.copy(quantity = 5)) is PurchaseOutcome.Bought)
        assertEquals(0, steps.billets)
        assertEquals(listOf(2_500), steps.spent)
    }

    @Test fun `solde insuffisant pour le total le manque est celui du total`() = runTest {
        val steps = FakeSteps(billets = 1_000)
        val outcome = PackPurchase(steps).buy(standard.copy(quantity = 3)) // 1 500
        assertEquals(PurchaseOutcome.InsufficientFunds(500), outcome)
        assertTrue(steps.log.isEmpty())
    }

    @Test fun `quantite hors de un a cinq refusee sans rien tirer ni debiter`() = runTest {
        val steps = FakeSteps(billets = 100_000)
        listOf(0, -1, 6, 100).forEach { quantity ->
            assertEquals(PurchaseOutcome.InvalidQuantity, PackPurchase(steps).buy(standard.copy(quantity = quantity)))
        }
        assertTrue(steps.log.isEmpty())
        assertEquals(100_000, steps.billets)
    }

    @Test fun `ecriture du lot en echec le total est rendu en une fois`() = runTest {
        val steps = FakeSteps(billets = 5_000).apply { storeError = IllegalStateException("disque plein") }
        val outcome = PackPurchase(steps).buy(standard.copy(quantity = 4))
        assertEquals(false, (outcome as PurchaseOutcome.Failed).charged)
        assertEquals(listOf(2_000), steps.spent)
        assertEquals(listOf(2_000), steps.refunded)
        assertEquals(5_000, steps.billets)
    }

    @Test fun `echec du tirage rien n'est debite`() = runTest {
        val steps = FakeSteps(billets = 5_000).apply { drawError = IllegalStateException("base illisible") }
        val outcome = PackPurchase(steps).buy(standard)
        assertEquals(false, (outcome as PurchaseOutcome.Failed).charged)
        assertEquals(listOf("draw"), steps.log)
        assertEquals(5_000, steps.billets)
    }

    @Test fun `depense refusee au paiement aucune carte n'est ecrite`() = runTest {
        // Le solde baisse entre la vérification et le paiement (autre dépense)
        val steps = FakeSteps(billets = 1_200)
        steps.onSpend = { steps.billets = 300 }
        assertEquals(PurchaseOutcome.InsufficientFunds(200), PackPurchase(steps).buy(standard))
        assertTrue(steps.stored.isEmpty())
    }

    @Test fun `depense en echec reseau rien n'est ecrit ni debite`() = runTest {
        val steps = FakeSteps(billets = 5_000).apply { spendError = IllegalStateException("refus du serveur") }
        val outcome = PackPurchase(steps).buy(standard)
        assertEquals(false, (outcome as PurchaseOutcome.Failed).charged)
        assertEquals(listOf("draw", "spend"), steps.log)
        assertEquals(5_000, steps.billets)
    }

    @Test fun `ecriture en echec le prix est rendu`() = runTest {
        val steps = FakeSteps(billets = 5_000).apply { storeError = IllegalStateException("disque plein") }
        val outcome = PackPurchase(steps).buy(standard)
        assertEquals(false, (outcome as PurchaseOutcome.Failed).charged)
        assertEquals(listOf("draw", "spend", "store", "refund"), steps.log)
        assertEquals(5_000, steps.billets)
    }

    @Test fun `ecriture et remboursement en echec l'issue le dit`() = runTest {
        val steps = FakeSteps(billets = 5_000).apply {
            storeError = IllegalStateException("disque plein")
            refundFails = true
        }
        assertEquals(true, (PackPurchase(steps).buy(standard) as PurchaseOutcome.Failed).charged)
    }

    @Test fun `changement de compte avant le paiement rien n'est debite`() = runTest {
        val steps = FakeSteps(billets = 5_000)
        val gate = CompletableDeferred<Unit>().also { steps.drawGate = it }
        val purchase = PackPurchase(steps)
        val outcome = async { purchase.buy(standard) }
        testScheduler.runCurrent()
        steps.owner = "uid:autre"
        gate.complete(Unit)
        assertEquals(PurchaseOutcome.BuyerChanged, outcome.await())
        assertEquals(listOf("draw"), steps.log)
        assertEquals(5_000, steps.billets)
    }

    @Test fun `portefeuille d'un autre joueur au paiement rien n'est debite`() = runTest {
        val steps = FakeSteps(billets = 5_000).apply { walletOwner = "uid:autre" }
        assertEquals(PurchaseOutcome.BuyerChanged, PackPurchase(steps).buy(standard))
        assertTrue(steps.stored.isEmpty())
        assertEquals(5_000, steps.billets)
    }

    @Test fun `changement de compte juste apres le debit le prix est rendu et rien n'est ecrit`() = runTest {
        val steps = FakeSteps(billets = 5_000)
        // Le portefeuille reste celui de l'acheteur, seule la session vue par la boutique a changé
        steps.walletOwner = "guest"
        steps.afterSpend = { steps.owner = "uid:autre" }
        assertEquals(PurchaseOutcome.BuyerChanged, PackPurchase(steps).buy(standard))
        assertEquals(listOf("draw", "spend", "refund"), steps.log)
        assertTrue(steps.stored.isEmpty())
        assertEquals(5_000, steps.billets)
    }

    @Test fun `changement de compte apres le debit sans remboursement possible l'issue le dit`() = runTest {
        val steps = FakeSteps(billets = 5_000)
        steps.afterSpend = {
            steps.walletOwner = "uid:autre"
            steps.owner = "uid:autre"
        }
        val outcome = PackPurchase(steps).buy(standard)
        assertEquals(true, (outcome as PurchaseOutcome.Failed).charged)
        assertTrue(steps.stored.isEmpty())
        assertEquals(4_500, steps.billets)
    }

    @Test fun `double confirmation un seul achat`() = runTest {
        val steps = FakeSteps(billets = 5_000)
        val gate = CompletableDeferred<Unit>().also { steps.drawGate = it }
        val purchase = PackPurchase(steps)
        val first = async { purchase.buy(standard) }
        testScheduler.runCurrent()
        assertEquals(PurchaseOutcome.AlreadyBuying, purchase.buy(standard))
        gate.complete(Unit)
        assertTrue(first.await() is PurchaseOutcome.Bought)
        assertEquals(4_500, steps.billets)
        assertEquals(1, steps.stored.size)
        // Le verrou est rendu : un nouvel achat passe
        steps.drawGate = null
        assertTrue(purchase.buy(standard) is PurchaseOutcome.Bought)
        assertEquals(4_000, steps.billets)
    }

    @Test fun `ecran ferme pendant le tirage rien n'est debite`() = runTest {
        val steps = FakeSteps(billets = 5_000)
        steps.drawGate = CompletableDeferred()
        val job = launch { PackPurchase(steps).buy(standard) }
        testScheduler.runCurrent()
        job.cancelAndJoin()
        assertEquals(listOf("draw"), steps.log)
        assertEquals(5_000, steps.billets)
    }

    @Test fun `ecran ferme pendant le paiement le pack paye est quand meme ecrit`() = runTest {
        val steps = FakeSteps(billets = 5_000)
        val purchase = PackPurchase(steps)
        lateinit var job: kotlinx.coroutines.Job
        steps.onSpend = { job.cancel() }
        job = launch { purchase.buy(standard) }
        job.join()
        assertEquals(listOf("draw", "spend", "store"), steps.log)
        assertEquals(listOf("pack-guest"), steps.stored)
        assertEquals(4_500, steps.billets)
    }
}
