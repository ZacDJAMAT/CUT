package com.saturne.cut.ui.screens.packopening.components.duplicate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.ui.screens.packopening.components.DuplicateBadge
import com.saturne.cut.ui.screens.packopening.components.animations.easeOutCubic
import com.saturne.cut.ui.screens.packopening.components.animations.lerpFloat
import kotlin.math.roundToInt

private val BILL_SIZE = 46.dp
private val BLAST_MAX_RADIUS = 80.dp
/** Montée du badge pendant qu'il se dissipe. */
private val TAG_RISE = 24.dp

/** Part finale de la vie du badge pendant laquelle il s'efface. */
private const val TAG_FADE_PORTION = 0.3f

private val BLAST_COLOR = Color(0xFFE8F1EA)

/** Part du vol consacrée à l'éclatement vers l'extérieur ; le reste est la course vers le compteur. */
private const val BURST_PORTION = 0.3f

/** Billet réduit à l'arrivée, comme s'il entrait dans le compteur. */
private const val ARRIVAL_SCALE = 0.55f

/** Part finale du vol pendant laquelle le billet s'efface. */
private const val FADE_PORTION = 0.12f

/** Position d'un billet : il éclate depuis la carte puis accélère vers le compteur. */
private fun FlyingBill.position(progress: Float): Offset = if (progress < BURST_PORTION) {
    lerp(from, burst, easeOutCubic(progress / BURST_PORTION))
} else {
    val t = (progress - BURST_PORTION) / (1f - BURST_PORTION)
    lerp(burst, to, t * t)
}

private fun lerp(a: Offset, b: Offset, t: Float) = Offset(lerpFloat(a.x, b.x, t), lerpFloat(a.y, b.y, t))

/**
 * Dessine par-dessus le bilan les ondes de choc des cartes qui explosent et les billets qui volent vers le compteur.
 * Purement visuel : aucun geste ne passe par cette couche, et TalkBack l'ignore.
 */
@Composable
internal fun DuplicateBillsOverlay(sequence: DuplicateSequence, modifier: Modifier = Modifier) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier.onGloballyPositioned { origin = it.positionInRoot() }) {
        sequence.blasts.forEach { blast ->
            key(blast.id) {
                Canvas(Modifier.matchParentSize()) {
                    val progress = blast.progress.value
                    val center = blast.center - origin
                    val radius = BLAST_MAX_RADIUS.toPx() * easeOutCubic(progress)
                    val alpha = (1f - progress).coerceIn(0f, 1f)
                    drawCircle(BLAST_COLOR.copy(alpha = alpha * 0.25f), radius, center)
                    drawCircle(BLAST_COLOR.copy(alpha = alpha * 0.8f), radius, center, style = Stroke(2.dp.toPx()))
                }
            }
        }
        sequence.tags.forEach { tag ->
            key(tag.id) {
                Box(
                    Modifier
                        .layout { measurable, constraints ->
                            // Posé centré sur la carte, quelle que soit sa taille
                            val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                            val point = tag.center - origin
                            layout(0, 0) { placeable.place((point.x - placeable.width / 2f).roundToInt(), (point.y - placeable.height / 2f).roundToInt()) }
                        }
                        .graphicsLayer {
                            val progress = tag.progress.value
                            translationY = -TAG_RISE.toPx() * progress
                            alpha = ((1f - progress) / TAG_FADE_PORTION).coerceIn(0f, 1f)
                        },
                ) { DuplicateBadge(tag.billets) }
            }
        }
        FlyingBills(sequence.bills, origin)
    }
}

/** Les billets en vol, dessinés depuis [origin] (le coin de la couche dans la racine) : la même image pour les doublons et pour la mise. */
@Composable
internal fun FlyingBills(bills: List<FlyingBill>, origin: Offset) {
    val painter = painterResource(R.drawable.ic_currency_billet)
    bills.forEach { bill ->
        key(bill.id) {
            Image(
                painter,
                contentDescription = null,
                modifier = Modifier
                    .size(BILL_SIZE)
                    .graphicsLayer {
                        val progress = bill.progress.value
                        val point = bill.position(progress) - origin
                        translationX = point.x - size.width / 2f
                        translationY = point.y - size.height / 2f
                        val scale = lerpFloat(1f, ARRIVAL_SCALE, ((progress - BURST_PORTION) / (1f - BURST_PORTION)).coerceIn(0f, 1f))
                        scaleX = scale
                        scaleY = scale
                        rotationZ = bill.spin * progress
                        alpha = ((1f - progress) / FADE_PORTION).coerceIn(0f, 1f)
                    },
            )
        }
    }
}
