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
        endTurn: Int? = null,
        expiresAt: Long? = now + 1,
        public: Boolean = true,
        stake: MatchStake = MatchStake(200, 200),
    ) = MatchInfo(
        "ABC234", "host", "guest", "Hôte", "Invité", emptyList(), emptyList(), OnlineProtocol.RULES_VERSION, 6, "h",
        guestSecret = null, hostSecret = null, status = status, end = end, endTurn = endTurn, expiresAtMillis = expiresAt,
        public = public, capA = stake.capA, capB = stake.capB, clapA = stake.clapA, clapB = stake.clapB,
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

    @Test fun `un Clap! de l'un monte aussi ce que l'autre doit payer d'avance, 50 de plus chacun`() {
        val clapped = match(stake = MatchStake(200, 200, clapA = 2))
        val host = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.Pay(100, 50), host.sync(clapped))
        val guest = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.Pay(100, 50), guest.sync(clapped, "guest"))
        assertEquals(400, host.balance)
        assertEquals(400, guest.balance)
        // Deux Clap! : 150 payés d'avance, jamais le bonus du dernier tour
        val both = match(stake = MatchStake(200, 200, clapA = 2, clapB = 3))
        assertEquals(StakeStep.Pay(150, 50), host.sync(both))
        assertEquals(StakeStep.None, host.sync(both))
        assertEquals(350, host.balance)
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
        assertEquals(StakeStep.None, me.sync(match(stake = MatchStake(200, 200, clapB = 1))))
        me.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, Seat.GUEST), endTurn = 6, stake = MatchStake(200, 200, clapB = 1)))
        // Payé 50, perdu 150 (100 et le bonus du dernier tour) : 100 encore dus, pris sur les 20 qui restent, sans passer sous zéro
        assertEquals(0, me.balance)
    }

    @Test fun `victoire, défaite, égalité, fin sans vainqueur`() {
        val clapped = MatchStake(200, 200, clapA = 1)
        val win = Account(StakeReceipt(100, false), 400)
        win.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.CLAIM, Seat.HOST), endTurn = 3, stake = clapped))
        assertEquals(600, win.balance)
        val loss = Account(StakeReceipt(100, false), 400)
        loss.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.CLAIM, Seat.HOST), endTurn = 3, stake = clapped), "guest")
        assertEquals(400, loss.balance)
        val draw = Account(StakeReceipt(50, false), 450)
        draw.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.SCORE, null), endTurn = 6))
        assertEquals(500, draw.balance)
        val desync = Account(StakeReceipt(100, false), 400)
        desync.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.DESYNC, null), endTurn = 4, stake = clapped))
        assertEquals(500, desync.balance)
    }

    @Test fun `fin au dernier tour, le bonus non payé d'avance se règle à la fin, gagnant et perdant`() {
        val end = MatchEnd(EndReason.SCORE, Seat.HOST)
        // Sans Clap! : 50 payés, 100 en jeu au dernier tour
        val win = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.Settle(50, 150), win.sync(match(MatchStatus.FINISHED, end, endTurn = 6)))
        assertEquals(600, win.balance)
        val loss = Account(StakeReceipt(50, false), 450)
        assertEquals(StakeStep.Settle(50, -50), loss.sync(match(MatchStatus.FINISHED, end, endTurn = 6), "guest"))
        assertEquals(400, loss.balance)
        // Deux Clap! : 150 payés, 200 en jeu
        val both = MatchStake(200, 200, clapA = 1, clapB = 2)
        val big = Account(StakeReceipt(150, false), 350)
        big.sync(match(MatchStatus.FINISHED, end, endTurn = 6, stake = both))
        assertEquals(700, big.balance)
        val bigLoss = Account(StakeReceipt(150, false), 350)
        bigLoss.sync(match(MatchStatus.FINISHED, end, endTurn = 6, stake = both), "guest")
        assertEquals(300, bigLoss.balance)
        // Même fin avant le dernier tour : pas de bonus
        val early = Account(StakeReceipt(50, false), 450)
        early.sync(match(MatchStatus.FINISHED, MatchEnd(EndReason.ABANDON, Seat.HOST), endTurn = 5), "guest")
        assertEquals(450, early.balance)
    }

    @Test fun `abandon au dernier tour ouvert, le bonus est dû par le perdant`() {
        val end = MatchEnd(EndReason.ABANDON, Seat.HOST)
        val quitter = Account(StakeReceipt(50, false), 450)
        quitter.sync(match(MatchStatus.FINISHED, end, endTurn = 6), "guest")
        assertEquals(400, quitter.balance)
        val stayer = Account(StakeReceipt(50, false), 450)
        stayer.sync(match(MatchStatus.FINISHED, end, endTurn = 6))
        assertEquals(600, stayer.balance)
    }

    @Test fun `règlement idempotent, appliqué une fois, puis plus rien, même relu`() {
        val finished = match(MatchStatus.FINISHED, MatchEnd(EndReason.CLAIM, Seat.HOST), endTurn = 2)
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
