package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.wallet.WalletRules
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Règlement de la mise ([StakeLedger.reconcile]) : paiement d'avance, règlement à la fin, remboursement, idempotence
 * (l'étape appliquée, le même appel ne fait plus rien), bornes du solde.
 */
class StakeLedgerTest {
    private val now = 1_000_000L

    private fun match(
        status: MatchStatus = MatchStatus.PLAYING,
        end: MatchEnd? = null,
        expiresAt: Long? = now + 1,
        public: Boolean = true,
        stake: MatchStake = MatchStake(200, 200),
    ) = MatchInfo(
        "ABC234", "host", "guest", "Hôte", "Invité", emptyList(), emptyList(), OnlineProtocol.RULES_VERSION, 6, "h",
        guestSecret = null, hostSecret = null, status = status, end = end, expiresAtMillis = expiresAt,
        public = public, capA = stake.capA, capB = stake.capB, clapA = stake.clapA, clapB = stake.clapB,
        acceptedA = stake.acceptedA, acceptedB = stake.acceptedB,
    )

    /** Un compte : son reçu et son solde, auxquels on applique les étapes comme le ferait la transaction. */
    private class Account(var receipt: StakeReceipt?, var balance: Int) {
        fun apply(step: StakeStep) {
            when (step) {
                StakeStep.None -> Unit
                is StakeStep.Pay -> { receipt = StakeReceipt(step.paid, settled = false); balance -= step.debit }
                is StakeStep.Settle -> { receipt = StakeReceipt(step.paid, settled = true); balance += step.credit }
            }
        }
    }

    private fun Account.sync(m: MatchInfo?, uid: String = "host"): StakeStep =
        StakeLedger.reconcile(receipt, m, uid, balance, now).also(::apply)

    @Test fun `partie lancée, 50 payés d'avance, une seule fois`() {
        val me = Account(null, 500)
        assertEquals(StakeStep.Pay(50, 50), me.sync(match()))
        assertEquals(StakeStep.None, me.sync(match()))
        assertEquals(450, me.balance)
    }

    @Test fun `mon Clap!, 50 de plus, l'acceptation adverse du Clap! de l'autre camp, 50 de plus pour moi`() {
        val host = Account(StakeReceipt(50, false), 450)
        host.sync(match(stake = MatchStake(200, 200, clapA = 2)))
        assertEquals(400, host.balance)
        val guest = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.None, guest.sync(match(stake = MatchStake(200, 200, clapA = 2)), "guest"))
        guest.sync(match(stake = MatchStake(200, 200, clapA = 2, acceptedA = true)), "guest")
        assertEquals(400, guest.balance)
    }

    @Test fun `avant la partie ou sans mise, rien`() {
        val me = Account(null, 500)
        assertEquals(StakeStep.None, me.sync(match(status = MatchStatus.WAITING)))
        assertEquals(StakeStep.None, me.sync(match(status = MatchStatus.JOINED)))
        assertEquals(StakeStep.None, me.sync(match(public = false)))
        assertEquals(StakeStep.None, me.sync(match(), uid = "intrus"))
    }

    @Test fun `solde insuffisant pour payer d'avance, rien maintenant, la perte se prélève au règlement`() {
        val me = Account(StakeReceipt(50, false), 20)
        assertEquals(StakeStep.None, me.sync(match(stake = MatchStake(200, 200, clapB = 1, acceptedB = true))))
        me.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, Seat.GUEST), stake = MatchStake(200, 200, clapB = 1, acceptedB = true)))
        // Payé 50, perdu 100 : 50 encore dus, pris sur les 20 qui restent, sans passer sous zéro
        assertEquals(0, me.balance)
    }

    @Test fun `victoire, défaite, égalité, fin sans vainqueur`() {
        val accepted = MatchStake(200, 200, clapA = 1, acceptedA = true)
        val win = Account(StakeReceipt(100, false), 400)
        win.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, Seat.HOST), stake = accepted))
        assertEquals(600, win.balance)
        val loss = Account(StakeReceipt(100, false), 400)
        loss.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, Seat.HOST), stake = accepted), "guest")
        assertEquals(400, loss.balance)
        val draw = Account(StakeReceipt(50, false), 450)
        draw.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, null)))
        assertEquals(500, draw.balance)
        val desync = Account(StakeReceipt(100, false), 400)
        desync.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.DESYNC, null), stake = accepted))
        assertEquals(500, desync.balance)
    }

    @Test fun `abandon pendant l'attente de mon Clap!, je gagne l'ancienne mise et récupère mon avance`() {
        val pending = MatchStake(200, 200, clapA = 3)
        val me = Account(StakeReceipt(100, false), 400)
        me.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.ABANDON, Seat.HOST), stake = pending))
        assertEquals(550, me.balance)
        val quitter = Account(StakeReceipt(50, false), 450)
        quitter.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.ABANDON, Seat.HOST), stake = pending), "guest")
        assertEquals(450, quitter.balance)
    }

    @Test fun `règlement idempotent, appliqué une fois, puis plus rien, même relu`() {
        val finished = match(MatchStatus.FINISHED, MatchEnd(EndReason.CLAIM, Seat.HOST))
        val me = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.Settle(50, 100), me.sync(finished))
        repeat(3) { assertEquals(StakeStep.None, me.sync(finished)) }
        assertEquals(StakeStep.None, me.sync(null))
        assertEquals(550, me.balance)
    }

    @Test fun `défaite sans reçu (app tuée avant de payer), la perte est prélevée , match fini sans enjeu, rien`() {
        val me = Account(null, 500)
        assertEquals(StakeStep.Settle(0, -50), me.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.CLAIM, Seat.GUEST))))
        assertEquals(450, me.balance)
        val other = Account(null, 500)
        assertEquals(StakeStep.None, other.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.ABANDON, null))))
    }

    @Test fun `match expiré sans fin, avance rendue, match disparu, reçu laissé tel quel`() {
        val gone = Account(StakeReceipt(100, false), 400)
        assertEquals(StakeStep.None, gone.sync(null))
        assertEquals(400, gone.balance)
        val expired = Account(StakeReceipt(50, false), 450)
        expired.sync(match(expiresAt = now - 1))
        assertEquals(500, expired.balance)
        assertEquals(StakeStep.None, Account(null, 500).sync(null))
    }

    @Test fun `gagnant sans reçu (paiement du lancement raté), réglé quand même à la concession`() {
        val winner = Account(null, 500)
        val finished = match(status = MatchStatus.FINISHED, end = MatchEnd(EndReason.SCORE, Seat.HOST))
        assertEquals(StakeStep.Settle(0, 50), winner.sync(finished))
        assertEquals(550, winner.balance)
        assertEquals(StakeStep.None, winner.sync(finished))
    }

    @Test fun `gagnant en attente de la concession, la mise reste engagée, rien n'est versé`() {
        val winner = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.None, winner.sync(match()))
        assertEquals(450, winner.balance)
    }

    @Test fun `gain borné au plafond du portefeuille`() {
        val rich = Account(StakeReceipt(50, false), WalletRules.MAX_BALANCE - 10)
        rich.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, Seat.HOST)))
        assertEquals(WalletRules.MAX_BALANCE, rich.balance)
    }
}
