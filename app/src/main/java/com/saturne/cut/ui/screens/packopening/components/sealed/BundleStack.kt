package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.BoosterPackTemplate
import com.saturne.cut.ui.components.BoosterStyle
import com.saturne.cut.ui.screens.packopening.components.animations.CUT_SCRIM_MAX_ALPHA
import com.saturne.cut.ui.screens.packopening.components.animations.drawCutFlash
import com.saturne.cut.ui.screens.packopening.components.animations.drawPackRimGlow
import com.saturne.cut.ui.screens.packopening.components.animations.easeInOutCubic
import kotlinx.coroutines.flow.first

/** Chaque pack de derrière dépasse du précédent de cette hauteur, par le haut (repère du sachet, avant l'approche). */
internal val BUNDLE_PEEK_DP = 8.dp

/** Assombrissement par rang : la pile recule dans l'ombre sans disparaître. */
private const val BUNDLE_SHADE_PER_RANK = 0.18f
private const val BUNDLE_MAX_SHADE = 0.6f

/**
 * Packs de derrière d'une ouverture groupée (rangs 1 à N-1), dessinés sous le pack de devant ([FloatingPack]) dont ils
 * suivent exactement la place ([applyPackTransform]) ; le pack de devant garde sa géométrie. Ils apparaissent en fondu
 * avec l'approche et, une fois le devant coupé, rejouent chacun sa découpe à son tour ([BundleTimeline]) : éclair (dessiné
 * par l'écran), rabat qui s'envole, bord lumineux, ondulation, puis chute avec le devant.
 *
 * Le rabat de derrière est un simple découpage, sans capture ni maillage : il est presque entièrement caché et ne
 * gondole jamais (seul le devant se coupe au doigt), ce qui évite une capture par pack.
 */
@Composable
internal fun BundleStack(
    state: SealedPackState,
    geometry: PackGeometry,
    motion: PackMotion,
    bob: () -> Float,
    style: BoosterStyle,
    modifier: Modifier = Modifier,
) {
    val count = rememberShownPackCount(state)
    if (count < 2) return
    Box(
        modifier.graphicsLayer {
            applyPackTransform(state, geometry, motion, bob())
            alpha = state.focus.value
        }
    ) {
        for (rank in count - 1 downTo 1) {
            key(rank) { BehindPack(state, geometry, rank, style) }
        }
    }
}

/**
 * Nombre de packs montrés : suit le groupe dès qu'il grandit ; un groupe abandonné garde sa pile le temps que le sachet
 * recule (elle s'efface avec l'approche), sauf si le sachet est de nouveau approché, seul cette fois.
 */
@Composable
private fun rememberShownPackCount(state: SealedPackState): Int {
    val count = state.timeline.packCount
    var shown by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count < shown) snapshotFlow { state.focus.value == 0f || state.stage != PackStage.IDLE }.first { it }
        shown = count
    }
    return shown
}

/** Un pack de derrière, remonté de [rank] fois [BUNDLE_PEEK_DP] : corps et rabat séparés par la ligne de découpe. */
@Composable
private fun BehindPack(state: SealedPackState, geometry: PackGeometry, rank: Int, style: BoosterStyle) {
    val packMs = { state.timeline.packMs(state.openingMs, rank) }
    Box(Modifier.graphicsLayer { translationY = -BUNDLE_PEEK_DP.toPx() * rank }) {
        BoosterPackTemplate(
            style = style,
            modifier = Modifier
                .graphicsLayer {
                    translationY = bodyDropY(state.lightMs, geometry.exitDistance(state.focus.value))
                    scaleY = bodyWobbleScale(packMs())
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    val lineY = size.height * CUT_LINE_FRACTION
                    clipRect(top = lineY) {
                        this@drawWithContent.drawContent()
                        drawBundleShade(rank, state.cutDim)
                    }
                    drawPackRimGlow(lineY, OpeningTimeline.rimGlow(packMs()))
                },
        )
        BoosterPackTemplate(
            style = style,
            modifier = Modifier
                .graphicsLayer {
                    val flight = easeInOutCubic(OpeningTimeline.flapFlight(packMs()))
                    val exit = geometry.flapExit(state.focus.value)
                    translationX = flight * exit.x
                    translationY = flight * exit.y
                    rotationZ = flight * FLAP_SPIN_DEGREES
                    transformOrigin = TransformOrigin(0.5f, CUT_LINE_FRACTION / 2f)
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    clipRect(bottom = size.height * CUT_LINE_FRACTION) {
                        this@drawWithContent.drawContent()
                        drawBundleShade(rank, state.cutDim)
                    }
                },
        )
    }
}

/**
 * Ombre d'un pack de derrière, limitée au calque du sachet ([BlendMode.SrcAtop]) : celle de son rang, à laquelle
 * s'ajoute le voile de la découpe ([cutDim] de 0 à 1), comme sur le pack de devant.
 */
private fun DrawScope.drawBundleShade(rank: Int, cutDim: Float) {
    val rankShade = (rank * BUNDLE_SHADE_PER_RANK).coerceAtMost(BUNDLE_MAX_SHADE)
    val alpha = 1f - (1f - rankShade) * (1f - cutDim * CUT_SCRIM_MAX_ALPHA)
    drawRect(Color.Black, alpha = alpha.coerceIn(0f, 1f), blendMode = BlendMode.SrcAtop)
}

/**
 * Éclair de chaque pack à son tour : le devant d'abord, puis la pile de derrière, remontée de [BUNDLE_PEEK_DP] par rang
 * (à l'échelle de l'approche) ; un seul avec un pack seul. Additifs, ils se superposent sans ordre de dessin.
 */
internal fun DrawScope.drawBundleFlashes(state: SealedPackState, geometry: PackGeometry, bob: Float) {
    val focus = state.focus.value
    val lineY = geometry.lineScreenY(focus, bob)
    val packWidth = geometry.mouthWidth(focus)
    val peekPx = BUNDLE_PEEK_DP.toPx() * geometry.scale(focus)
    for (rank in 0 until state.timeline.packCount) {
        val packMs = state.timeline.packMs(state.openingMs, rank)
        drawCutFlash(
            lineY = lineY - peekPx * rank,
            packWidth = packWidth,
            grow = OpeningTimeline.flashGrow(packMs),
            thin = OpeningTimeline.flashThin(packMs),
        )
    }
}
