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
import com.saturne.cut.ui.components.CutCard
import kotlinx.coroutines.delay

/**
 * Reprend les cartes du bilan, les rassemble en pile, puis les expédie comme un
 * paquet vers l'onglet Boosters. La dernière carte est dessinée en dernier, donc
 * reste naturellement au premier plan.
 */
@Composable
fun CatalogTransferAnimation(
    pack: BoosterPackResult,
    sourceBounds: Map<String, Rect>,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gatherProgress = remember(pack) { Animatable(0f) }
    val exitProgress = remember(pack) { Animatable(0f) }
    val density = LocalDensity.current
    var originInRoot by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(pack) {
        gatherProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 260,
                easing = FastOutSlowInEasing,
            ),
        )
        // La pile reste formée un instant avant de partir.
        delay(140)
        exitProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 520,
                easing = FastOutSlowInEasing,
            ),
        )
        delay(40)
        onFinished()
    }

    BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { coordinates ->
            originInRoot = coordinates.positionInRoot()
        },
    ) {
        val cardWidthPx = with(density) { 240.dp.toPx() }
        val depthStepX = with(density) { 3.dp.toPx() }
        val depthStepY = with(density) { 4.dp.toPx() }
        val stackCenter = Offset(
            x = constraints.maxWidth * 0.5f,
            y = constraints.maxHeight * 0.52f,
        )
        val boostersExit = Offset(
            x = constraints.maxWidth * 0.125f,
            y = constraints.maxHeight + with(density) { 120.dp.toPx() },
        )
        val gathered = gatherProgress.value

        pack.slots.forEachIndexed { index, slot ->
            val column = index % 2
            val row = index / 2
            val fallbackCenter = Offset(
                x = constraints.maxWidth * if (column == 0) 0.27f else 0.73f,
                y = constraints.maxHeight * (0.28f + row * 0.22f),
            )
            val source = sourceBounds[slot.card.id]
            val sourceCenter = source?.center?.minus(originInRoot) ?: fallbackCenter
            val cardsBehind = pack.slots.lastIndex - index
            val stackedCenter = stackCenter + Offset(
                x = -cardsBehind * depthStepX,
                y = cardsBehind * depthStepY,
            )
            val gatheredCenter = lerp(sourceCenter, stackedCenter, gathered)

            // La première carte entraîne le paquet ; les suivantes la suivent.
            val followerDelay = index * 0.09f
            val followerProgress = ((exitProgress.value - followerDelay) / (1f - followerDelay))
                .coerceIn(0f, 1f)
            val currentCenter = lerp(gatheredCenter, boostersExit, followerProgress)

            val sourceScale = source
                ?.let { (it.width / cardWidthPx).coerceAtMost(1f) }
                ?: 0.62f
            val stackedScale = sourceScale * 0.58f
            val scale = lerp(sourceScale, stackedScale, gathered) *
                (1f - (followerProgress * 0.28f))

            CutCard(
                card = slot.card,
                modifier = Modifier
                    .align(Alignment.Center)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        rotationZ = -cardsBehind * 1.2f * (1f - followerProgress)
                        translationX = currentCenter.x - (constraints.maxWidth / 2f)
                        translationY = currentCenter.y - (constraints.maxHeight / 2f)
                    },
            )
        }
    }
}

private fun lerp(start: Offset, end: Offset, fraction: Float): Offset = Offset(
    x = start.x + (end.x - start.x) * fraction,
    y = start.y + (end.y - start.y) * fraction,
)

private fun lerp(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction
