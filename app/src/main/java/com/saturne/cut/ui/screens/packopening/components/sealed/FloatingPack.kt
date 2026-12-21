package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.BoosterPackTemplate
import com.saturne.cut.ui.components.BoosterStyle
import com.saturne.cut.ui.screens.packopening.components.animations.CUT_SCRIM_MAX_ALPHA
import com.saturne.cut.ui.screens.packopening.components.animations.drawCutGuide
import com.saturne.cut.ui.screens.packopening.components.animations.drawCutScrim
import com.saturne.cut.ui.screens.packopening.components.animations.drawCutWire
import com.saturne.cut.ui.screens.packopening.components.animations.drawPackRimGlow
import com.saturne.cut.ui.screens.packopening.components.animations.drawPackSheen
import com.saturne.cut.ui.screens.packopening.components.animations.easeInOutCubic
import kotlin.math.PI
import kotlin.math.sin

private const val CAMERA_DISTANCE = 12f

/** Le rabat tourne de cet angle en s'envolant vers la droite (pile de derrière comprise). */
internal const val FLAP_SPIN_DEGREES = 20f

/** La main du geste à faire se pose sous le milieu du sachet, à l'écart de la ligne de découpe. */
private val TapHintDrop = 80.dp

/** Soulèvement de la lèvre coupée au bord de départ, découpe complète. */
private val CurlLift = 10.dp

/** Après l'arrachement, le corps ondule : deux oscillations amorties de 1,5 % en hauteur, depuis le bas. */
private const val WOBBLE_AMPLITUDE = 0.015f
private const val WOBBLE_OSCILLATIONS = 2f
private const val TWO_PI_F = (2 * PI).toFloat()

/**
 * Le sachet à l'écran : lévitation, inclinaison, approche, puis rabat qui s'envole en ruban et corps qui ondule puis
 * descend. Le sachet est dessiné en deux morceaux séparés par la ligne de découpe, jointifs tant qu'il n'est pas coupé.
 * Dès que le sachet est approché, le rabat est une image capturée ([FlapSnapshot]) déformée par [FlapMesh] : il gondole
 * pendant la découpe puis se tord en s'envolant. Avant la capture (ou en lévitation), c'est un simple découpage.
 *
 * @param style logo du pack acheté (le sachet lui-même ne change jamais)
 * @param showTapHint sachet au repos et écran non touché : une main ([TapHint]) montre qu'il faut l'approcher d'un appui.
 */
@Composable
internal fun FloatingPack(
    state: SealedPackState,
    geometry: PackGeometry,
    motion: PackMotion,
    bob: () -> Float,
    style: BoosterStyle,
    showTapHint: Boolean,
    modifier: Modifier = Modifier,
) {
    val screenDensity = LocalDensity.current
    val mesh = remember(screenDensity) {
        with(screenDensity) { FlapMesh(PackWidth.toPx(), PackHeight.toPx() * CUT_LINE_FRACTION, CurlLift.toPx()) }
    }
    val snapshot = rememberFlapSnapshot(geometry.focusScale)
    val scissors = rememberVectorPainter(Icons.Filled.ContentCut)
    // Le maillage prend le relais dès que la capture est prête, sauf en lévitation où le reflet doit couvrir tout le sachet
    val meshed = { snapshot.bitmap != null && state.stage != PackStage.IDLE }
    Box(modifier.graphicsLayer { applyPackTransform(state, geometry, motion, bob()) }) {
        PackBody(state, geometry, style)
        PackFlap(state, geometry, style, mesh, snapshot, meshed)
        Spacer(
            Modifier
                .matchParentSize()
                .drawBehind {
                    val lineY = size.height * CUT_LINE_FRACTION
                    val ms = state.openingMs
                    // L'éclair remplace la ligne et la traînée dès que le sachet cède
                    drawCutGuide(
                        lineY = lineY,
                        alpha = state.focus.value * state.guideAlpha.value * (1f - OpeningTimeline.flashGrow(ms)),
                        march = motion.marchPhase,
                        scissors = scissors,
                    )
                    // Au premier plan, par-dessus le rabat qui gondole : le fil suit la découpe sur le bord du corps,
                    // puis s'efface dans l'éclair quand le sachet cède (avant que le corps ondule ou descende)
                    drawCutWire(
                        lineY = lineY,
                        progress = state.cutProgress,
                        fromRight = state.cutFromRight,
                        alpha = state.cutAlpha.value * (1f - OpeningTimeline.flashGrow(ms)),
                        flicker = motion.marchPhase,
                    )
                }
        )
        TapHint(
            visible = showTapHint,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = TapHintDrop)
                // Le retour en lévitation repasse par IDLE pendant que le sachet recule : la main attend qu'il soit posé
                .graphicsLayer { alpha = 1f - state.focus.value },
        )
    }
}

/**
 * Place du sachet à l'écran (lévitation, inclinaison, approche), partagée avec la pile de derrière ([BundleStack]) pour
 * qu'elle suive exactement le pack de devant.
 */
internal fun GraphicsLayerScope.applyPackTransform(state: SealedPackState, geometry: PackGeometry, motion: PackMotion, bob: Float) {
    val focus = state.focus.value
    scaleX = geometry.scale(focus)
    scaleY = scaleX
    translationY = geometry.translationY(focus, bob)
    rotationY = state.tilt.value
    rotationZ = motion.swayDegrees() * (1f - focus)
    cameraDistance = CAMERA_DISTANCE * density
}

/** Corps du sachet : voile de la découpe, liseré du bord ouvert, ondulation puis chute (accélérée) hors de l'écran. */
@Composable
private fun PackBody(state: SealedPackState, geometry: PackGeometry, style: BoosterStyle) {
    BoosterPackTemplate(
        style = style,
        modifier = Modifier
            .graphicsLayer {
                translationY = bodyDropY(state.lightMs, geometry.exitDistance(state.focus.value))
                scaleY = bodyWobbleScale(state.openingMs)
                transformOrigin = TransformOrigin(0.5f, 1f)
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                val lineY = size.height * CUT_LINE_FRACTION
                clipRect(top = lineY) {
                    this@drawWithContent.drawContent()
                    drawCutScrim(state.cutDim, BlendMode.SrcAtop)
                    drawPackSheen(state.tiltFraction)
                }
                drawPackRimGlow(lineY, OpeningTimeline.rimGlow(state.openingMs))
            },
    )
}

/** Chute (accélérée) du corps hors de l'écran, au temps [lightMs] de la lumière, commun à toute la pile. */
internal fun bodyDropY(lightMs: Float, exitDistance: Float): Float {
    val drop = OpeningTimeline.bodyDrop(lightMs)
    return drop * drop * drop * exitDistance
}

/** Hauteur relative du corps qui ondule, au temps [packMs] propre à sa découpe. */
internal fun bodyWobbleScale(packMs: Float): Float {
    val wobble = OpeningTimeline.bodyWobble(packMs)
    return 1f + WOBBLE_AMPLITUDE * sin(wobble * WOBBLE_OSCILLATIONS * TWO_PI_F) * (1f - wobble)
}

/**
 * Rabat du sachet : déplacé le long de [PackGeometry.flapExit] en tournant. En maillage, la capture est tordue et
 * ombrée par sommet (le voile y passe par la luminosité des sommets) ; sinon, découpage du haut du sachet.
 */
@Composable
private fun PackFlap(state: SealedPackState, geometry: PackGeometry, style: BoosterStyle, mesh: FlapMesh, snapshot: FlapSnapshot, meshed: () -> Boolean) {
    BoosterPackTemplate(
        style = style,
        modifier = Modifier
            .graphicsLayer {
                val flight = easeInOutCubic(OpeningTimeline.flapFlight(state.openingMs))
                val exit = geometry.flapExit(state.focus.value)
                translationX = flight * exit.x
                translationY = flight * exit.y
                rotationZ = flight * FLAP_SPIN_DEGREES
                transformOrigin = TransformOrigin(0.5f, CUT_LINE_FRACTION / 2f)
                // Le maillage déborde au-dessus du sachet en gondolant : pas de calque hors écran qui le rognerait
                compositingStrategy = if (meshed()) CompositingStrategy.Auto else CompositingStrategy.Offscreen
            }
            .drawWithContent {
                val lineY = size.height * CUT_LINE_FRACTION
                if (state.stage != PackStage.IDLE) with(snapshot) { recordOnce(lineY) }
                if (meshed()) {
                    mesh.deform(
                        cut = state.cutProgress * state.cutAlpha.value,
                        fromRight = state.cutFromRight,
                        flight = OpeningTimeline.flapFlight(state.openingMs),
                        brightness = 1f - CUT_SCRIM_MAX_ALPHA * state.cutDim,
                    )
                    with(snapshot) { drawFlapMesh(mesh) }
                } else {
                    clipRect(bottom = lineY) {
                        this@drawWithContent.drawContent()
                        drawCutScrim(state.cutDim, BlendMode.SrcAtop)
                        drawPackSheen(state.tiltFraction)
                    }
                }
            },
    )
}
