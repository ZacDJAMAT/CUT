package com.saturne.cut.ui.screens.packopening.components.duplicate

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.domain.wallet.DuplicateReward
import com.saturne.cut.ui.components.CurrencyBadge
import com.saturne.cut.ui.components.CurrencyLook
import com.saturne.cut.ui.components.CurrencyStickerSize
import com.saturne.cut.ui.components.CutCard
import com.saturne.cut.ui.screens.packopening.components.DuplicateBadge
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

// Aperçus pour régler le visuel des doublons sans lancer l'émulateur :
//  - « Badge DOUBLON sur la carte » : le badge posé sur une carte qui explose, une rareté par aperçu ;
//  - « Animation : image à X % » : l'explosion figée à plusieurs instants ;
//  - « Animation : en boucle » : la vraie séquence (passer l'aperçu en mode interactif).

private const val SCENE_WIDTH_DP = 360
private const val SCENE_HEIGHT_DP = 520
private val PLACEHOLDER_SIZE = DpSize(110.dp, 150.dp)
private val SCENE_BACKGROUND = Color(0xFF0A090F)
private const val PREVIEW_BASE_BILLETS = 1250

private class RarityProvider : PreviewParameterProvider<CardRarity> {
    override val values = CardRarity.entries.asSequence()
}

private class FrameProvider : PreviewParameterProvider<Float> {
    override val values = sequenceOf(0.1f, 0.3f, 0.55f, 0.85f)
}

@Preview(widthDp = 320, heightDp = 460, backgroundColor = 0xFF121212, showBackground = true, name = "Badge DOUBLON sur la carte")
@Composable
private fun DuplicateRevealPreview(@PreviewParameter(RarityProvider::class) rarity: CardRarity) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.TopCenter) {
        Box(contentAlignment = Alignment.Center) {
            CutCard(CutCardModel(id = rarity.name, name = "Pulp Fiction", kind = CardKind.MOVIE, rarity = rarity, subtitle = "1994"))
            DuplicateBadge(DuplicateReward.billets(rarity), animated = false)
        }
    }
}

/** Trois cartes factices (commune, rare, épique) et le badge de billets, à des places connues. */
@Composable
private fun PreviewScene(sequence: DuplicateSequence, currentBillets: Int, content: @Composable BoxScope.() -> Unit = {}) {
    Box(Modifier.size(SCENE_WIDTH_DP.dp, SCENE_HEIGHT_DP.dp).background(SCENE_BACKGROUND)) {
        sceneCards().forEach { (id, center) ->
            val gone = id in sequence.removed
            val exploding = id in sequence.exploding
            Box(
                Modifier
                    .offset(center.x - PLACEHOLDER_SIZE.width / 2, center.y - PLACEHOLDER_SIZE.height / 2)
                    .size(PLACEHOLDER_SIZE.width, PLACEHOLDER_SIZE.height)
                    .graphicsLayer { scaleX = if (exploding) 1.1f else 1f; scaleY = scaleX }
                    .alpha(if (gone) 0f else if (exploding) 0.5f else 1f)
                    .background(Color(0xFF6F727B), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) { Text(id.uppercase(), color = Color.White) }
        }
        CurrencyBadge(
            balance = sequence.shownBillets(currentBillets),
            look = CurrencyLook.BILLET,
            motion = true,
            modifier = Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = 20.dp),
        )
        content()
    }
}

private fun sceneCards(): List<Pair<String, DpOffset>> = listOf(
    "a" to DpOffset(95.dp, 150.dp),
    "b" to DpOffset(265.dp, 150.dp),
    "c" to DpOffset(95.dp, 360.dp),
)

private val PreviewItems = listOf(
    DuplicateItem("a", CardRarity.COMMON, DuplicateReward.billets(CardRarity.COMMON)),
    DuplicateItem("b", CardRarity.RARE, DuplicateReward.billets(CardRarity.RARE)),
    DuplicateItem("c", CardRarity.EPIC, DuplicateReward.billets(CardRarity.EPIC)),
)

@Composable
private fun rememberTargets(): Pair<Map<String, Offset>, Offset> {
    val density = LocalDensity.current
    return remember(density) {
        with(density) {
            sceneCards().associate { (id, c) -> id to Offset(c.x.toPx(), c.y.toPx()) } to
                Offset((SCENE_WIDTH_DP - 16 - CurrencyStickerSize.value / 2).dp.toPx(), 20.dp.toPx() + 18.dp.toPx())
        }
    }
}

/** Explosion simultanée des trois doublons, figée à [frame] (0..1) : onde de choc et billets étalés comme en vrai. */
@Preview(name = "Animation : image à X %", widthDp = SCENE_WIDTH_DP, heightDp = SCENE_HEIGHT_DP, showBackground = true)
@Composable
private fun DuplicateFramePreview(@PreviewParameter(FrameProvider::class) frame: Float) {
    val (centers, target) = rememberTargets()
    val sequence = remember(frame) {
        DuplicateSequence(PreviewItems, PREVIEW_BASE_BILLETS).also { seq ->
            PreviewItems.forEachIndexed { cardIndex, item ->
                val from = centers.getValue(item.cardId)
                val count = billCount(item.rarity)
                val values = splitBillets(item.billets, count)
                seq.blasts += Blast(cardIndex, from, initialProgress = (frame * 2.5f).coerceIn(0f, 1f))
                seq.tags += DuplicateTag(cardIndex, from, item.billets, initialProgress = frame)
                values.forEachIndexed { index, value ->
                    val angle = index * 2f * Math.PI.toFloat() / count
                    val progress = (frame - index * 0.05f).coerceIn(0f, 1f)
                    if (progress > 0f) {
                        seq.bills += FlyingBill(
                            id = cardIndex * 100 + index, from = from,
                            burst = from + Offset(cos(angle) * 150f, sin(angle) * 150f),
                            to = target, value = value, spin = if (index % 2 == 0) 40f else -40f, initialProgress = progress,
                        )
                    }
                }
            }
        }
    }
    PreviewScene(sequence, PREVIEW_BASE_BILLETS) { DuplicateBillsOverlay(sequence, Modifier.fillMaxSize()) }
}

/** La vraie séquence, relancée en boucle : à regarder en mode interactif. */
@Preview(name = "Animation : en boucle (mode interactif)", widthDp = SCENE_WIDTH_DP, heightDp = SCENE_HEIGHT_DP, showBackground = true)
@Composable
private fun DuplicateLoopPreview() {
    val (centers, target) = rememberTargets()
    var run by remember { mutableIntStateOf(0) }
    val sequence = remember(run) { DuplicateSequence(PreviewItems, PREVIEW_BASE_BILLETS) }
    LaunchedEffect(sequence) {
        sequence.play(cardCenter = { centers[it] }, target = { target }, onBillArrived = {}, onFinished = {})
        delay(1500)
        run++
    }
    PreviewScene(sequence, PREVIEW_BASE_BILLETS + sequence.total) { DuplicateBillsOverlay(sequence, Modifier.fillMaxSize()) }
}
