package com.saturne.cut.ui.screens.packopening.components.duplicate

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.saturne.cut.domain.model.CardRarity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Un doublon du pack : la carte qui explose et les billets qu'elle rapporte. */
internal data class DuplicateItem(val cardId: String, val rarity: CardRarity, val billets: Int)

/** Nombre de billets qui s'envolent d'un doublon : plus la carte est rare, plus l'explosion est généreuse. */
internal fun billCount(rarity: CardRarity): Int = when (rarity) {
    CardRarity.COMMON -> 3
    CardRarity.RARE -> 5
    CardRarity.EPIC -> 7
    CardRarity.LEGENDARY -> 10
    CardRarity.MYTHIC -> 12
}

/** Répartit [total] billets en [parts] parts entières (somme exacte, écart d'au plus 1) : le compteur monte de la valeur de chaque billet. */
internal fun splitBillets(total: Int, parts: Int): List<Int> {
    require(parts >= 1) { "Au moins une part" }
    val base = total / parts
    val extra = total % parts
    return List(parts) { base + if (it < extra) 1 else 0 }
}

/** Un billet en vol : part de la carte, éclate un peu vers l'extérieur, puis file vers le compteur. */
@Stable
internal class FlyingBill(
    val id: Int,
    val from: Offset,
    val burst: Offset,
    val to: Offset,
    val value: Int,
    val spin: Float,
    initialProgress: Float = 0f,
) {
    val progress = Animatable(initialProgress)
}

/** Badge « DOUBLON +N » posé sur une carte qui explose ; [progress] (0..1) mène son apparition, sa montée et sa disparition. */
@Stable
internal class DuplicateTag(val id: Int, val center: Offset, val billets: Int, initialProgress: Float = 0f) {
    val progress = Animatable(initialProgress)
}

/** Onde de choc au centre d'une carte qui explose. */
@Stable
internal class Blast(val id: Int, val center: Offset, initialProgress: Float = 0f) {
    val progress = Animatable(initialProgress)
}

private const val START_DELAY_MS = 450L
private const val EXPLODE_MS = 260L
internal const val BILL_STAGGER_MS = 40L
internal const val BILL_FLIGHT_MS = 750
private const val BLAST_MS = 380
private const val TAG_MS = 1100
private const val BURST_RADIUS_MIN_PX = 90f
private const val BURST_RADIUS_RANGE_PX = 110f

/**
 * Séquence des doublons au bilan d'un pack : tous les doublons explosent en même temps, leurs billets filent vers le compteur
 * de billets et celui-ci monte à chaque arrivée. Les billets sont déjà crédités au compte (à la découpe du sachet) :
 * la séquence ne fait que rejouer la montée du solde à partir de [baseBillets].
 *
 * Passable à tout moment ([skip]) : l'état final est alors posé d'un coup.
 */
@Stable
internal class DuplicateSequence(val items: List<DuplicateItem>, private val baseBillets: Int) {
    val total: Int = items.sumOf { it.billets }

    /** Cartes en train d'exploser (elles se dissolvent). */
    var exploding by mutableStateOf(emptySet<String>())
        private set

    /** Cartes parties : elles ont quitté la grille. */
    var removed by mutableStateOf(emptySet<String>())
        private set

    /** Billets arrivés au compteur depuis le début de la séquence. */
    private var arrived by mutableIntStateOf(0)

    /** Vrai quand tout est joué (ou passé) : cartes et bouton sont de nouveau utilisables. */
    var done by mutableStateOf(items.isEmpty())
        private set

    val bills = mutableStateListOf<FlyingBill>()
    val blasts = mutableStateListOf<Blast>()
    val tags = mutableStateListOf<DuplicateTag>()

    private val skipRequested = CompletableDeferred<Unit>()
    private var nextId = 0

    /** Solde à afficher : celui d'avant le pack qui monte à chaque billet, puis le solde réel une fois la séquence finie. */
    fun shownBillets(current: Int): Int = if (done) current else baseBillets + arrived

    fun skip() {
        skipRequested.complete(Unit)
    }

    /**
     * Joue la séquence. [cardCenter] donne le centre d'une carte dans la racine, [target] celui du compteur ; [onBillArrived]
     * est appelé à chaque billet arrivé, [onFinished] une fois, que la séquence soit allée au bout ou ait été passée.
     */
    suspend fun play(cardCenter: (String) -> Offset?, target: () -> Offset, onBillArrived: () -> Unit, onFinished: () -> Unit) {
        coroutineScope {
            val steps = launch { runSteps(cardCenter, target, onBillArrived) }
            val watcher = launch { skipRequested.await(); steps.cancel() }
            steps.join()
            watcher.cancel()
        }
        finishNow()
        onFinished()
    }

    /** Pas d'animation (animations réduites) : état final tout de suite. */
    fun finishNow() {
        bills.clear()
        blasts.clear()
        tags.clear()
        exploding = emptySet()
        removed = items.mapTo(HashSet()) { it.cardId }
        arrived = total
        done = true
    }

    private suspend fun runSteps(cardCenter: (String) -> Offset?, target: () -> Offset, onBillArrived: () -> Unit) = coroutineScope {
        delay(START_DELAY_MS)
        // Tous les doublons explosent en même temps
        exploding = items.mapTo(HashSet()) { it.cardId }
        for (item in items) {
            val center = cardCenter(item.cardId)
            if (center != null) {
                launch { explode(center) }
                launch { showTag(item, center) }
                launch { throwBills(item, center, target, onBillArrived) }
            } else {
                // Carte non mesurée (hors écran) : ses billets sont comptés tout de suite
                arrived += item.billets
            }
        }
        delay(EXPLODE_MS)
        removed = items.mapTo(HashSet()) { it.cardId }
    }

    private suspend fun showTag(item: DuplicateItem, center: Offset) {
        val tag = DuplicateTag(nextId++, center, item.billets)
        tags += tag
        tag.progress.animateTo(1f, tween(TAG_MS, easing = LinearEasing))
        tags -= tag
    }

    private suspend fun explode(center: Offset) {
        val blast = Blast(nextId++, center)
        blasts += blast
        blast.progress.animateTo(1f, tween(BLAST_MS))
        blasts -= blast
    }

    private suspend fun throwBills(item: DuplicateItem, center: Offset, target: () -> Offset, onBillArrived: () -> Unit) = coroutineScope {
        val random = Random(item.cardId.hashCode())
        val values = splitBillets(item.billets, billCount(item.rarity))
        values.forEachIndexed { index, value ->
            val bill = scatteredBill(nextId++, center, target(), value, random)
            launch {
                delay(index * BILL_STAGGER_MS)
                bills += bill
                bill.progress.animateTo(1f, tween(BILL_FLIGHT_MS))
                bills -= bill
                arrived += bill.value
                onBillArrived()
            }
        }
    }
}

/** Un billet qui éclate de [from] dans une direction au hasard, puis file vers [to] : le même envol pour les doublons et pour la mise. */
internal fun scatteredBill(id: Int, from: Offset, to: Offset, value: Int, random: Random): FlyingBill {
    val angle = random.nextFloat() * 2f * Math.PI.toFloat()
    val radius = BURST_RADIUS_MIN_PX + random.nextFloat() * BURST_RADIUS_RANGE_PX
    return FlyingBill(id, from, from + Offset(cos(angle) * radius, sin(angle) * radius), to, value, spin = (random.nextFloat() - 0.5f) * 90f)
}
