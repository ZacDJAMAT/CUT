package com.saturne.cut.domain.battle.online

import com.saturne.cut.domain.wallet.WalletRules
import kotlin.math.min

/**
 * Mise en billets d'un match de la recherche d'adversaire (salon public), à la façon de Marvel Snap : 50 billets au
 * départ, doublés par chaque Clap! accepté (200 au plus). Chaque joueur a un Clap! par partie, aux tours 1 à 5 ; le Clap!
 * d'un camp est accepté par le premier coup adverse d'un tour qui suit celui du Clap!. Jusque-là, quitter coûte l'ancienne
 * mise. Les mêmes calculs sont dans `firestore.rules`.
 *
 * [capA] et [capB] : ce que chaque joueur pouvait payer en entrant (50, 100 ou 200) ; [clapA] et [clapB] : tour du Clap!
 * de ce camp, null sans Clap! ; [acceptedA] et [acceptedB] : le Clap! de ce camp a été accepté.
 */
data class MatchStake(
    val capA: Int,
    val capB: Int,
    val clapA: Int? = null,
    val clapB: Int? = null,
    val acceptedA: Boolean = false,
    val acceptedB: Boolean = false,
) {
    /** Plafond de la partie : ce que le plus pauvre des deux peut payer. */
    val cap: Int get() = min(capA, capB)

    fun clapOf(seat: Seat): Int? = if (seat == Seat.HOST) clapA else clapB

    fun acceptedOf(seat: Seat): Boolean = if (seat == Seat.HOST) acceptedA else acceptedB

    private val acceptedCount: Int get() = listOf(acceptedA, acceptedB).count { it }

    private val clapCount: Int get() = listOfNotNull(clapA, clapB).size

    /** Mise en jeu : ce que le vainqueur gagne et ce que le perdant perd, en billets. */
    val stake: Int get() = ClapStakes.BASE shl acceptedCount

    /** Le Clap! de [seat] attend encore d'être accepté par l'adversaire. */
    fun pending(seat: Seat): Boolean = clapOf(seat) != null && !acceptedOf(seat)

    /** Mise que vaudra la partie si les Clap! en attente sont acceptés ; null sans Clap! en attente. */
    val next: Int? get() = if (pending(Seat.HOST) || pending(Seat.GUEST)) ClapStakes.BASE shl clapCount else null

    /** Billets engagés par [seat] : la mise en jeu, doublée par son propre Clap! en attente (payé d'avance). */
    fun engaged(seat: Seat): Int = ClapStakes.BASE shl (acceptedCount + if (pending(seat)) 1 else 0)

    /**
     * [seat] peut Claper au tour [turn] : pas encore de Clap! de sa part, tour 1 à [ClapStakes.LAST_CLAP_TURN], son coup
     * du tour pas encore parti, et la mise doublée encore dans le plafond.
     */
    fun canClap(seat: Seat, turn: Int, moveSent: Boolean): Boolean =
        clapOf(seat) == null && turn in 1..ClapStakes.LAST_CLAP_TURN && !moveSent && (ClapStakes.BASE shl (clapCount + 1)) <= cap

    fun withClap(seat: Seat, turn: Int): MatchStake = if (seat == Seat.HOST) copy(clapA = turn) else copy(clapB = turn)

    /** Le coup de [seat] au tour [turn] accepte le Clap! adverse : il le suit et ne l'a pas encore accepté. */
    fun mustAccept(seat: Seat, turn: Int): Boolean {
        val clap = clapOf(seat.opponent) ?: return false
        return turn > clap && !acceptedOf(seat.opponent)
    }

    /** Gain (ou perte, négatif) de [seat] à la fin [end] : la mise en jeu, 0 sans vainqueur ou avant la fin. */
    fun net(seat: Seat, end: MatchEnd?): Int = when (end?.winner) {
        null -> 0
        seat -> stake
        else -> -stake
    }
}

object ClapStakes {
    /** Mise de base d'un match public, en billets : le coût d'une recherche d'adversaire. */
    const val BASE = 50

    /** Dernier tour où l'on peut Claper. */
    const val LAST_CLAP_TURN = 5

    /** Mise la plus haute, en billets (deux Clap! acceptés). */
    const val MAX_STAKE = BASE * 4

    /** Plafond d'un joueur qui a [balance] billets : 200, 100 ou 50 ; null sous la mise de base (recherche refusée). */
    fun capFor(balance: Int): Int? = listOf(MAX_STAKE, BASE * 2, BASE).firstOrNull { it <= balance }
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
 * - Partie en cours : les billets engagés sont payés d'avance (si le solde le permet).
 * - Partie finie : le reçu est réglé ; on reçoit ce qu'on a payé, plus ou moins la mise en jeu. Un écart entre payé et
 *   engagé (Clap! refusé, app tuée avant de payer) se corrige ici.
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
                val delta = paid + stake.net(seat, match.end)
                if (receipt == null && delta == 0) StakeStep.None else settle(paid, delta, balance)
            }
            MatchStatus.PLAYING -> {
                val expired = match.expiresAtMillis?.let { nowMillis > it } == true
                if (expired) return if (receipt == null) StakeStep.None else settle(paid, paid, balance)
                val debit = stake.engaged(seat) - paid
                if (debit > 0 && balance >= debit) StakeStep.Pay(paid + debit, debit) else StakeStep.None
            }
        }
    }

    private fun settle(paid: Int, delta: Int, balance: Int): StakeStep.Settle =
        StakeStep.Settle(paid, (balance + delta).coerceIn(0, WalletRules.MAX_BALANCE) - balance)
}
