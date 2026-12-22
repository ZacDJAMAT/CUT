package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.saturne.cut.ui.screens.packopening.components.duplicate.BILL_FLIGHT_MS
import com.saturne.cut.ui.screens.packopening.components.duplicate.BILL_STAGGER_MS
import com.saturne.cut.ui.screens.packopening.components.duplicate.BURST_RADIUS_MIN_PX
import com.saturne.cut.ui.screens.packopening.components.duplicate.BURST_RADIUS_RANGE_PX
import com.saturne.cut.ui.screens.packopening.components.duplicate.FlyingBill
import com.saturne.cut.ui.screens.packopening.components.duplicate.FlyingBills
import com.saturne.cut.ui.screens.packopening.components.duplicate.splitBillets
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Un billet pour tant de billets mis : de 3 à 10 billets volent de chaque côté. */
private const val BILLS_MIN = 3
private const val BILLS_MAX = 10
private const val BILLS_PER_BILLET = 10

/** Points de départ et d'arrivée des billets de la mise, mesurés dans la racine : ma cagnotte, la bannière adverse, la mise. */
@Stable
internal class StakeAnchors {
    var wallet by mutableStateOf(Offset.Unspecified)
    var opponent by mutableStateOf(Offset.Unspecified)
    var pot by mutableStateOf(Offset.Unspecified)

    val measured: Boolean get() = wallet.isSpecified && opponent.isSpecified && pot.isSpecified
}

private val Offset.isSpecified: Boolean get() = this != Offset.Unspecified

/**
 * La mise qui se remplit : des billets partent de ma cagnotte et de la bannière adverse vers la mise, avec le même envol que
 * les doublons d'un pack (ils éclatent un peu, puis filent vers leur but). [pot] est le montant affiché de la mise, il monte à
 * chaque billet arrivé ; [moved] est la part de chaque joueur déjà sortie de sa cagnotte, elle monte à chaque billet parti de la mienne.
 * Les billets sont déjà payés (voir `StakeLedger`) : la séquence ne fait que rejouer le mouvement à l'écran.
 */
@Stable
internal class StakeTransfer(initialPot: Int) {
    var pot by mutableIntStateOf(initialPot)
        private set
    var moved by mutableIntStateOf(initialPot / 2)
        private set
    val bills = mutableStateListOf<FlyingBill>()
    private var nextId = 0

    /** Amène la mise affichée à [toPot] ; sans animation ([animate] faux, ou points pas encore mesurés), d'un coup. */
    suspend fun play(toPot: Int, anchors: StakeAnchors, animate: Boolean) {
        val share = (toPot - pot) / 2
        if (share <= 0 || !animate || !anchors.measured) return snapTo(toPot)
        try {
            coroutineScope {
                launch { throwBills(share, anchors.wallet, anchors.pot, mine = true) }
                launch { throwBills(share, anchors.opponent, anchors.pot, mine = false) }
            }
        } finally {
            // Terminé ou interrompu : le montant exact, sans billet resté en vol
            snapTo(toPot)
        }
    }

    private fun snapTo(toPot: Int) {
        bills.clear()
        pot = toPot
        moved = toPot / 2
    }

    private suspend fun throwBills(amount: Int, from: Offset, to: Offset, mine: Boolean) = coroutineScope {
        val random = Random(nextId + if (mine) 1 else 2)
        val values = splitBillets(amount, (amount / BILLS_PER_BILLET).coerceIn(BILLS_MIN, BILLS_MAX))
        values.forEachIndexed { index, value ->
            val angle = random.nextFloat() * 2f * Math.PI.toFloat()
            val radius = BURST_RADIUS_MIN_PX + random.nextFloat() * BURST_RADIUS_RANGE_PX
            val bill = FlyingBill(
                id = nextId++,
                from = from,
                burst = from + Offset(cos(angle) * radius, sin(angle) * radius),
                to = to,
                value = value,
                spin = (random.nextFloat() - 0.5f) * 90f,
            )
            launch {
                delay(index * BILL_STAGGER_MS)
                bills += bill
                // Le billet quitte la cagnotte : son solde baisse tout de suite
                if (mine) moved += value
                bill.progress.animateTo(1f, tween(BILL_FLIGHT_MS))
                bills -= bill
                pot += value
            }
        }
    }
}

/** Couche des billets de la mise, par-dessus tout l'écran : purement visuelle, aucun geste ne la traverse. */
@Composable
internal fun StakeBillsOverlay(transfer: StakeTransfer, modifier: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot() }) { FlyingBills(transfer.bills, origin) }
}
