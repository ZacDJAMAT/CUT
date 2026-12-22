package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.wallet.WalletRules
import kotlin.math.min

/**
 * Mise en billets d'un match de la recherche d'adversaire (salon public), à la façon de Marvel Snap. Les deux joueurs
 * misent la même somme ; le vainqueur gagne celle de l'adversaire. Départ à 50 billets chacun ; chaque Clap! (un par
 * joueur, tours 1 à 5, avant son coup du tour) ajoute 50 chacun tout de suite, sans acceptation ; le dernier tour
 * ([ClapStakes.LAST_TURN]) ajoute 50 chacun d'office, Clap! ou non. Au plus 200 chacun, 400 au total, dans le plafond de
 * la partie. Les mêmes calculs sont dans `firestore.rules`.
 *
 * [capA] et [capB] : ce que chaque joueur pouvait payer en entrant (50, 100, 150 ou 200) ; [clapA] et [clapB] : tour du
 * Clap! de ce camp, null sans Clap!.
 */
data class MatchStake(
    val capA: Int,
    val capB: Int,
    val clapA: Int? = null,
    val clapB: Int? = null,
) {
    /** Plafond de la partie : ce que le plus pauvre des deux peut payer. */
    val cap: Int get() = min(capA, capB)

    fun clapOf(seat: Seat): Int? = if (seat == Seat.HOST) clapA else clapB

    private val clapCount: Int get() = listOfNotNull(clapA, clapB).size

    /**
     * Mise de chaque joueur sans le bonus du dernier tour : la base plus 50 par Clap! ; c'est aussi ce qui est payé
     * d'avance, par les deux joueurs, dès qu'un Clap! (même adverse) est écrit.
     */
    val stake: Int get() = ClapStakes.BASE * (1 + clapCount)

    /** Mise de chaque joueur au tour [turn] : le bonus du dernier tour s'ajoute dès qu'il est ouvert, dans le plafond. */
    fun stakeAt(turn: Int): Int = stakeFor(lastTurnOpen = turn >= ClapStakes.LAST_TURN)

    /** Mise de chaque joueur, bonus du dernier tour compris si [lastTurnOpen] ; jamais au-delà du plafond. */
    fun stakeFor(lastTurnOpen: Boolean): Int = min(stake + if (lastTurnOpen) ClapStakes.BASE else 0, cap)

    /**
     * [seat] peut Claper au tour [turn] : pas encore de Clap! de sa part, tour 1 à [ClapStakes.LAST_CLAP_TURN], son coup
     * du tour pas encore parti, et la mise augmentée encore dans le plafond.
     */
    fun canClap(seat: Seat, turn: Int, moveSent: Boolean): Boolean =
        clapOf(seat) == null && turn in 1..ClapStakes.LAST_CLAP_TURN && !moveSent && ClapStakes.BASE * (clapCount + 2) <= cap

    fun withClap(seat: Seat, turn: Int): MatchStake = if (seat == Seat.HOST) copy(clapA = turn) else copy(clapB = turn)

    /**
     * Gain (ou perte, négatif) de [seat] à la fin [end] : la mise de chaque joueur, 0 sans vainqueur ou avant la fin.
     * [endTurn] : tour de la fin, 6 quand le dernier tour a été ouvert (le bonus est alors dû, même non payé d'avance).
     */
    fun net(seat: Seat, end: MatchEnd?, endTurn: Int?): Int {
        val amount = stakeFor(lastTurnOpen = endTurn == ClapStakes.LAST_TURN)
        return when (end?.winner) {
            null -> 0
            seat -> amount
            else -> -amount
        }
    }
}

object ClapStakes {
    /** Mise de base de chaque joueur d'un match public, en billets : le coût d'une recherche d'adversaire. */
    const val BASE = 50

    /** Dernier tour de la partie : la mise y monte d'office de [BASE] pour chacun. */
    const val LAST_TURN = 6

    /** Dernier tour où l'on peut Claper. */
    const val LAST_CLAP_TURN = 5

    /** Mise la plus haute de chaque joueur, en billets (deux Clap! et le dernier tour). */
    const val MAX_STAKE = BASE * 4

    /** Plafond d'un joueur qui a [balance] billets : 200, 150, 100 ou 50 ; null sous la mise de base (recherche refusée). */
    fun capFor(balance: Int): Int? = listOf(MAX_STAKE, BASE * 3, BASE * 2, BASE).firstOrNull { it <= balance }
}

/** Reçu de mise d'un match (`users/{uid}/stakes/{code}`) : billets déjà débités, et règlement fait une fois pour toutes. */
data class StakeReceipt(val paid: Int, val settled: Boolean)

/** Ce qu'il faut écrire pour amener le reçu à l'état du match. */
sealed interface StakeStep {
    /** Rien à faire : déjà réglé, partie pas commencée, ou solde insuffisant pour payer d'avance (réglé à la fin). */
    data object None : StakeStep

    /** Débite [debit] billets et porte le reçu à [paid]. */
    data class Pay(val paid: Int, val debit: Int) : StakeStep

    /** Règle le match : [credit] billets (négatif : débit) ajoutés au solde, reçu réglé, [paid] inchangé. */
    data class Settle(val paid: Int, val credit: Int) : StakeStep
}

/**
 * Règlement de la mise, sans effet de bord : ce qu'il faut écrire pour que le reçu [receipt] (null s'il n'existe pas)
 * suive le match [match] (null s'il a disparu) vu par le compte [uid], qui a [balance] billets. Idempotent : une fois
 * l'étape appliquée, le même appel rend [StakeStep.None].
 *
 * - Partie en cours : la mise (sans le bonus du dernier tour) est payée d'avance (si le solde le permet) ; un Clap!
 *   adverse l'augmente aussi pour moi.
 * - Partie finie : le reçu est réglé ; on reçoit ce qu'on a payé, plus ou moins la mise finale (bonus du dernier tour
 *   compris, non payé d'avance). Un écart entre payé et dû (app tuée avant de payer) se corrige ici.
 * - Match expiré sans fin : ce qui a été payé est rendu. Match disparu (TTL) : rien, le reçu reste tel quel (les règles
 *   ne peuvent plus rien vérifier).
 *
 * Le solde reste entre 0 et [WalletRules.MAX_BALANCE] (les règles Firestore font la même borne).
 */
object StakeLedger {
    fun reconcile(receipt: StakeReceipt?, match: MatchInfo?, uid: String, balance: Int, nowMillis: Long): StakeStep {
        if (receipt?.settled == true) return StakeStep.None
        val paid = receipt?.paid ?: 0
        if (match == null) return StakeStep.None
        val stake = match.stake ?: return StakeStep.None
        val seat = Seat.entries.firstOrNull { match.uidOf(it) == uid } ?: return StakeStep.None
        return when (match.status) {
            MatchStatus.WAITING, MatchStatus.JOINED -> StakeStep.None
            MatchStatus.FINISHED -> {
                val delta = paid + stake.net(seat, match.end, match.endTurn)
                if (receipt == null && delta == 0) StakeStep.None else settle(paid, delta, balance)
            }
            MatchStatus.PLAYING -> {
                val expired = match.expiresAtMillis?.let { nowMillis > it } == true
                if (expired) return if (receipt == null) StakeStep.None else settle(paid, paid, balance)
                val debit = stake.stake - paid
                if (debit > 0 && balance >= debit) StakeStep.Pay(paid + debit, debit) else StakeStep.None
            }
        }
    }

    private fun settle(paid: Int, delta: Int, balance: Int): StakeStep.Settle =
        StakeStep.Settle(paid, (balance + delta).coerceIn(0, WalletRules.MAX_BALANCE) - balance)
}
