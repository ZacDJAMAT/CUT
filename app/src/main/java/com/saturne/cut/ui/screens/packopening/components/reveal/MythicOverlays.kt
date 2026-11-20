package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.saturne.cut.R
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LoopingRawVideo
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MythicCrawl
import kotlin.math.cos
import kotlin.math.sin

/** L'écran noir déborde de l'écran, pour rester plein malgré le tremblement. */
private const val BLACKOUT_OVERSCAN = 1.3f
private const val SHAKE_AMPLITUDE_DP = 24f

/** Écran noir de la mythique, et le titre et la description du mythe (lus dans la base) visibles par le trou que le feu perce. */
@Composable
internal fun MythicBlackout(mythic: MythicFallAnimation, card: CutCardModel, metrics: RevealMetrics) {
    Box(
        Modifier
            .requiredSize((metrics.widthDp * BLACKOUT_OVERSCAN).dp, (metrics.heightDp * BLACKOUT_OVERSCAN).dp)
            .graphicsLayer { alpha = mythic.blackoutAlpha.value }
            .background(Color.Black)
    )
    card.mythRecord?.takeIf { it.isNotBlank() }?.let { mythTitle ->
        MythicCrawl(
            title = mythTitle,
            description = card.mythDescription,
            widthDp = metrics.widthDp,
            progress = { mythic.crawlProgress.value },
            alpha = { mythic.crawlAlpha.value },
            modifier = Modifier.requiredSize(metrics.widthDp.dp, metrics.heightDp.dp),
        )
    }
}

/** Verre brisé en plein écran à l'impact de la carte mythique (le noir de la vidéo est rendu transparent). */
@Composable
internal fun MythicShatter(mythic: MythicFallAnimation, metrics: RevealMetrics) {
    LoopingRawVideo(
        resId = R.raw.mythic_shatter,
        loop = false,
        screenBlend = true,
        alpha = { mythic.shatterAlpha.value },
        modifier = Modifier.requiredSize(metrics.widthDp.dp, metrics.heightDp.dp),
    )
}

/** Tout l'écran tremble à l'impact de la carte mythique, de plus en plus faiblement ([shake] de 1 à 0). */
internal fun Modifier.mythicImpactShake(shake: () -> Float): Modifier = graphicsLayer {
    val s = shake()
    if (s > 0f) {
        val amplitude = s * s * SHAKE_AMPLITUDE_DP * density
        translationX = sin(s * 83f) * amplitude
        translationY = cos(s * 67f + 1f) * amplitude
    }
}
