package com.saturne.cut.ui.screens.packopening.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.ui.components.CardDimensions
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.screens.packopening.components.animations.lerpFloat
import kotlinx.coroutines.delay

/**
 * Reprend les cartes du bilan, les rassemble en pile, puis les expédie comme un
 * paquet vers l'onglet Collection ([targetInRoot], centre de l'onglet dans la racine),
 * où elles rétrécissent et s'effacent. La dernière carte est dessinée en dernier, donc
 * reste naturellement au premier plan.
 */
@Composable
fun CatalogTransferAnimation(
    pack: BoosterPackResult,
    sourceBounds: Map<String, Rect>,
    targetInRoot: Offset?,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gatherProgress = remember(pack) { Animatable(0f) }
    val exitProgress = remember(pack) { Animatable(0f) }
    val density = LocalDensity.current
    var originInRoot by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(pack) {
        gatherProgress.animateTo(1f, tween(durationMillis = 260, easing = FastOutSlowInEasing))
        // La pile reste formée un instant avant de partir.
        delay(140)
        exitProgress.animateTo(1f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
        delay(40)
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { coordinates ->
            originInRoot = coordinates.positionInRoot()
        },
    ) {
        val layout = TransferLayout(
            width = constraints.maxWidth.toFloat(),
            height = constraints.maxHeight.toFloat(),
            cardWidthPx = with(density) { CardDimensions.Width.toPx() },
            depthStep = with(density) { Offset(3.dp.toPx(), 4.dp.toPx()) },
            exitBelowPx = with(density) { 120.dp.toPx() },
        )
        pack.cards.forEachIndexed { index, card ->
            val motion = layout.cardMotion(
                index = index,
                lastIndex = pack.cards.lastIndex,
                source = sourceBounds[card.id],
                originInRoot = originInRoot,
                targetInRoot = targetInRoot,
                gathered = gatherProgress.value,
                exit = exitProgress.value,
            )
            CutCard(
                card = card,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        alpha = motion.alpha
                        scaleX = motion.scale
                        scaleY = motion.scale
                        rotationZ = motion.rotation
                        translationX = motion.center.x - (layout.width / 2f)
                        translationY = motion.center.y - (layout.height / 2f)
                    },
            )
        }
    }
}

private class CardMotion(val center: Offset, val scale: Float, val rotation: Float, val alpha: Float)

/** Échelle d'arrivée : la carte finit à peu près à la taille de l'icône de l'onglet. */
private const val TARGET_SCALE = 0.12f

/** Part finale du trajet pendant laquelle la carte s'efface en entrant dans l'onglet. */
private const val FADE_OUT_FRACTION = 0.3f

/** Trajectoire de chaque carte : de sa place dans le bilan vers la pile, puis de la pile vers l'onglet Collection. */
private class TransferLayout(
    val width: Float,
    val height: Float,
    private val cardWidthPx: Float,
    private val depthStep: Offset,
    exitBelowPx: Float,
) {
    private val stackCenter = Offset(x = width * 0.5f, y = height * 0.52f)
    /** Repli si l'onglet n'a pas été mesuré : sous le bas de l'écran, au milieu. */
    private val fallbackExit = Offset(x = width * 0.5f, y = height + exitBelowPx)

    fun cardMotion(
        index: Int,
        lastIndex: Int,
        source: Rect?,
        originInRoot: Offset,
        targetInRoot: Offset?,
        gathered: Float,
        exit: Float,
    ): CardMotion {
        val sourceCenter = source?.center?.minus(originInRoot) ?: fallbackCenter(index)
        val cardsBehind = lastIndex - index
        val stackedCenter = stackCenter + Offset(x = -cardsBehind * depthStep.x, y = cardsBehind * depthStep.y)
        val gatheredCenter = lerpOffset(sourceCenter, stackedCenter, gathered)

        // La première carte entraîne le paquet ; les suivantes la suivent.
        val followerDelay = index * 0.09f
        val followerProgress = ((exit - followerDelay) / (1f - followerDelay)).coerceIn(0f, 1f)

        val sourceScale = source?.let { (it.width / cardWidthPx).coerceAtMost(1f) } ?: 0.62f
        val stackedScale = sourceScale * 0.58f
        val exitCenter = targetInRoot?.minus(originInRoot) ?: fallbackExit
        val fadeStart = 1f - FADE_OUT_FRACTION
        return CardMotion(
            center = lerpOffset(gatheredCenter, exitCenter, followerProgress),
            scale = lerpFloat(lerpFloat(sourceScale, stackedScale, gathered), TARGET_SCALE, followerProgress),
            rotation = -cardsBehind * 1.2f * (1f - followerProgress),
            alpha = 1f - ((followerProgress - fadeStart) / FADE_OUT_FRACTION).coerceIn(0f, 1f),
        )
    }

    /** Place approximative dans la grille de 2 colonnes, si la carte n'a pas été mesurée. */
    private fun fallbackCenter(index: Int): Offset {
        val column = index % 2
        val row = index / 2
        return Offset(x = width * if (column == 0) 0.27f else 0.73f, y = height * (0.28f + row * 0.22f))
    }
}

private fun lerpOffset(start: Offset, end: Offset, fraction: Float): Offset = Offset(
    x = lerpFloat(start.x, end.x, fraction),
    y = lerpFloat(start.y, end.y, fraction),
)
