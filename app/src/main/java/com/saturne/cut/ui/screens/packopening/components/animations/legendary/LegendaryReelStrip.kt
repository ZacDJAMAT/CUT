package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random
import androidx.compose.ui.util.lerp
import com.saturne.cut.R
import com.saturne.cut.domain.model.LegendaryInfoItem
import com.saturne.cut.ui.components.LegendaryRevealState
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Dimensions de la bobine dans CutCard (240x436 dp) : 12 dp de perforations de chaque côté d'une affiche 196x294. */
val ReelWidth = 220.dp
val ReelHeight = 302.dp
private val PerforationWidth = 12.dp

/** Décalage vertical du centre de la bobine par rapport au centre de la carte. */
val ReelCenterOffsetY = 9.dp

/** Une image de pellicule = 156 dp, soit exactement 13 pas de perforation de 12 dp (défilement sans raccord). */
private val FrameHeight = 156.dp
private val FrameGap = 12.dp
private const val PERFORATION_STEPS_PER_FRAME = 13

/** Les infos sont séparées de dizaines d'images vides que la pellicule avale à toute vitesse. */
private const val FIRST_INFO_FRAME = 24
private const val INFO_FRAME_STRIDE = 36
fun infoFrameIndex(infoIndex: Int) = FIRST_INFO_FRAME + INFO_FRAME_STRIDE * infoIndex

/** Vitesse (images/s) à partir de laquelle l'image est entièrement floue. */
private const val FULL_BLUR_SPEED = 12f

// Pas de fond derrière le texte : une ombre sombre le détache de la vidéo
private val textShadow = Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 2f), blurRadius = 14f)

/**
 * Pellicule qui traverse la carte : dessinée DERRIÈRE elle (la carte a une fenêtre à la place de l'affiche),
 * dans le repère de la carte donc elle suit exactement son zoom. [progress] = 0 la cache entièrement derrière la carte,
 * 1 la déploie sur [extendedHeight] : elle sort alors par le haut et le bas de la carte et déborde de l'écran.
 * En revenant vers 0, ses extrémités rentrent derrière les bords de la carte.
 *
 * Les infos sont déjà sur leurs images. La pellicule ([scroller]) défile sans jamais s'arrêter, très vite entre deux infos
 * (avec un flou de mouvement) et lentement quand une info la traverse.
 *
 * [burn] (carte mythique) donne l'avancée du feu, de 0 à 1 : il part du milieu et consume la pellicule.
 */
@Composable
fun LegendaryReelStrip(
    state: LegendaryRevealState,
    scroller: ReelScroller,
    progress: () -> Float,
    extendedHeight: Dp,
    modifier: Modifier = Modifier,
    burn: (() -> Float)? = null,
) {
    val scroll = { scroller.position }

    // Impulsion (1 -> 0) à l'impact d'une info : léger tremblement et petit rebond du texte (avec la vibration du téléphone)
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(state.impact) {
        if (state.impact > 0) {
            pulse.snapTo(1f)
            pulse.animateTo(0f, tween(700, easing = LinearOutSlowInEasing))
        }
    }
    // Flou de mouvement : 0 à l'arrêt, 1 à pleine vitesse
    val blur = { (scroller.speed / FULL_BLUR_SPEED).coerceIn(0f, 1f) }

    Box(
        modifier = modifier
            .offset(y = ReelCenterOffsetY)
            .requiredSize(ReelWidth, extendedHeight)
            // Le trou de la brûlure est effacé dans le calque : il doit être composé hors-écran
            .then(if (burn != null) Modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen) else Modifier)
            .drawWithContent {
                val visibleHeight = lerp(ReelHeight.toPx(), size.height, progress())
                val top = (size.height - visibleHeight) / 2f
                clipRect(left = 0f, top = top, right = size.width, bottom = size.height - top) {
                    this@drawWithContent.drawContent()
                }
                val fire = burn?.invoke() ?: 0f
                if (fire > 0f) drawMythicBurn(fire, fire * MYTHIC_BURN_MS / 1000f)
            }
            .background(Color.Black)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = PerforationWidth)
        ) {
            LoopingRawVideo(resId = R.raw.legendary_film_overlay, modifier = Modifier.fillMaxSize())
            LegendaryFilmStripOverlay(modifier = Modifier.fillMaxSize(), showFrameBars = false)

            // Séparateurs de toutes les images (la plupart sont vides)
            FrameSeparators(scroll = scroll, blur = blur, modifier = Modifier.fillMaxSize())

            // Seules les images porteuses d'info sont de vrais composables
            state.frames.forEachIndexed { infoIndex, item ->
                val k = infoFrameIndex(infoIndex)
                InfoFrame(
                    item = item,
                    offsetFromCenter = { scroll() - k },
                    blur = blur,
                    pulse = { pulse.value },
                    modifier = Modifier.offset {
                        val frameHeight = FrameHeight.toPx()
                        val centerY = extendedHeight.toPx() / 2f
                        IntOffset(0, (centerY + (scroll() - k) * frameHeight - frameHeight / 2f).roundToInt())
                    }
                )
            }
        }
        ConfettiBurst(impact = state.confetti, modifier = Modifier.fillMaxSize())
        PerforatedEdges(
            phase = { (scroll() * PERFORATION_STEPS_PER_FRAME) % 1f },
            blur = blur,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Barres sombres entre les images ; à grande vitesse elles s'étirent et pâlissent en traînées. */
@Composable
private fun FrameSeparators(scroll: () -> Float, blur: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = scroll()
        val b = blur()
        val frameHeight = FrameHeight.toPx()
        val gap = lerp(FrameGap.toPx(), FrameHeight.toPx() * 0.6f, b)
        val alpha = lerp(0.85f, 0.4f, b)
        val centerY = size.height / 2f
        val framesAround = (size.height / frameHeight / 2f).toInt() + 3
        val base = floor(s).toInt()
        for (k in (base - framesAround)..(base + framesAround)) {
            val frameBottom = centerY + (s - k) * frameHeight + frameHeight / 2f
            val barTop = frameBottom - FrameGap.toPx()
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black.copy(alpha = alpha), Color.Transparent),
                    startY = barTop - (gap - FrameGap.toPx()) / 2f,
                    endY = barTop + FrameGap.toPx() + (gap - FrameGap.toPx()) / 2f,
                ),
                topLeft = Offset(0f, barTop - (gap - FrameGap.toPx()) / 2f),
                size = Size(size.width, gap),
            )
            if (b < 0.5f) {
                drawLine(
                    LegendaryGold.copy(alpha = 0.35f * (1f - b * 2f)),
                    Offset(0f, barTop),
                    Offset(size.width, barTop),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

/**
 * Image de pellicule portant une info. La pellicule n'a aucune animation propre : seul le texte s'anime
 * (il grossit en approchant du milieu, avec un petit rebond à l'impact).
 */
@Composable
private fun InfoFrame(
    item: LegendaryInfoItem,
    offsetFromCenter: () -> Float,
    blur: () -> Float,
    pulse: () -> Float,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FrameHeight)
            .graphicsLayer {
                // L'image elle-même ne grossit pas : seul son texte le fait. Le texte, flou à grande vitesse, se précise progressivement quand la pellicule ralentit
                val b = blur()
                alpha = 1f - smoothstep(0.3f, 0.9f, b)
            }
            .padding(bottom = FrameGap),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    // Le texte grossit en approchant du milieu, avec un petit rebond à l'impact
                    val closeness = 1f - min(abs(offsetFromCenter()), 2f) / 2f
                    val scale = 1f + (0.25f + 0.12f * pulse()) * closeness
                    scaleX = scale
                    scaleY = scale
                }
                .widthIn(max = 172.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = item.label,
                color = LegendaryGold,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(shadow = textShadow),
            )
            Text(
                // Pendant le défilement, les dates se réduisent à leur année
                text = item.shortValue ?: item.value,
                color = Color(0xFFFFF6D6),
                fontSize = if (item.isFlag) 34.sp else 15.sp,
                lineHeight = if (item.isFlag) 40.sp else 18.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Serif,
                textAlign = TextAlign.Center,
                style = LocalTextStyle.current.copy(shadow = textShadow),
            )
        }
    }
}

private class ConfettiPiece(
    /** Point de départ et vitesse, en dp et dp/s, relatifs au centre de la pellicule. */
    val x0: Float,
    val y0: Float,
    val vx: Float,
    val vy: Float,
    /** Délai (s) avant de tomber, pour que les confettis arrivent en flux et non d'un bloc. */
    val delay: Float,
    val sway: Float,
    val width: Float,
    val height: Float,
    val angle: Float,
    val spin: Float,
    val flutter: Float,
    val color: Color,
)

private val ConfettiColors = listOf(
    Color(0xFFFFC94D), Color(0xFFFFF1B8), Color(0xFFFFD54F), Color(0xFFE6A800),
    Color(0xFFFFE082), Color(0xFFFFB300), Color(0xFFFFF6D6),
)

private const val CONFETTI_SECONDS = 2.6f
private const val CONFETTI_GRAVITY = 260f
/** Demi-largeur et demi-hauteur de la zone visible une fois la carte zoomée (en dp, repère de la carte). */
private const val CONFETTI_HALF_WIDTH = 115f
private const val CONFETTI_HALF_HEIGHT = 250f

/**
 * Pluie de confettis dorés à chaque impact d'info : ils entrent par le haut et par les deux côtés de la pellicule,
 * tombent en tournant, en papillonnant et en se balançant, puis s'effacent.
 */
@Composable
private fun ConfettiBurst(impact: Int, modifier: Modifier = Modifier) {
    val time = remember { Animatable(CONFETTI_SECONDS) }
    val pieces = remember(impact) {
        val random = Random(impact * 7919)
        List(90) {
            val fromTop = random.nextFloat() < 0.55f
            val side = if (random.nextBoolean()) -1f else 1f
            ConfettiPiece(
                x0 = if (fromTop) (random.nextFloat() * 2f - 1f) * CONFETTI_HALF_WIDTH else side * (CONFETTI_HALF_WIDTH + 6f),
                y0 = if (fromTop) -CONFETTI_HALF_HEIGHT - random.nextFloat() * 30f
                else -CONFETTI_HALF_HEIGHT + random.nextFloat() * (CONFETTI_HALF_HEIGHT * 1.1f),
                // Par les côtés, ils entrent vers l'intérieur ; par le haut, ils dérivent légèrement
                vx = if (fromTop) (random.nextFloat() - 0.5f) * 70f else -side * (70f + random.nextFloat() * 130f),
                vy = 40f + random.nextFloat() * 120f,
                delay = random.nextFloat() * 0.25f,
                sway = random.nextFloat() * 2f * PI.toFloat(),
                width = 4f + random.nextFloat() * 5f,
                height = 6f + random.nextFloat() * 8f,
                angle = random.nextFloat() * 360f,
                spin = (random.nextFloat() - 0.5f) * 900f,
                flutter = 4f + random.nextFloat() * 8f,
                color = ConfettiColors[random.nextInt(ConfettiColors.size)],
            )
        }
    }
    LaunchedEffect(impact) {
        if (impact > 0) {
            time.snapTo(0f)
            time.animateTo(CONFETTI_SECONDS, tween((CONFETTI_SECONDS * 1000).toInt(), easing = LinearEasing))
        }
    }

    Canvas(modifier = modifier) {
        val t = time.value
        if (impact == 0 || t >= CONFETTI_SECONDS) return@Canvas
        val origin = Offset(center.x, center.y - FrameGap.toPx() / 2f)
        pieces.forEach { p ->
            val local = t - p.delay
            if (local <= 0f) return@forEach
            val fade = 1f - smoothstep(0.6f * CONFETTI_SECONDS, CONFETTI_SECONDS, local)
            val x = origin.x + (p.x0 + p.vx * local + sin(local * 3f + p.sway) * 14f).dp.toPx()
            val y = origin.y + (p.y0 + p.vy * local + 0.5f * CONFETTI_GRAVITY * local * local).dp.toPx()
            val flap = abs(cos(local * p.flutter))
            rotate(degrees = p.angle + p.spin * local, pivot = Offset(x, y)) {
                drawRect(
                    color = p.color.copy(alpha = fade),
                    topLeft = Offset(x - p.width.dp.toPx() / 2f, y - p.height.dp.toPx() * flap / 2f),
                    size = Size(p.width.dp.toPx(), p.height.dp.toPx() * flap),
                )
            }
        }
    }
}

private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Perforations des deux bords ; à grande vitesse elles se fondent en deux traînées dorées. */
@Composable
private fun PerforatedEdges(phase: () -> Float, blur: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val band = PerforationWidth.toPx()
        val step = 12.dp.toPx()
        val holeW = 5.dp.toPx()
        val holeH = 7.dp.toPx()
        val startY = phase() * step - step
        val b = blur()

        listOf(0f, size.width - band).forEach { bandX ->
            drawRect(Color(0xFF060509), Offset(bandX, 0f), Size(band, size.height))
            drawHoles(bandX, band, startY, step, holeW, holeH, 1f - b)
            if (b > 0f) {
                drawRect(
                    LegendaryGold.copy(alpha = 0.35f * b),
                    Offset(bandX + (band - holeW) / 2f, 0f),
                    Size(holeW, size.height),
                )
            }
        }
    }
}

private fun DrawScope.drawHoles(
    bandX: Float,
    band: Float,
    startY: Float,
    step: Float,
    holeW: Float,
    holeH: Float,
    alpha: Float,
) {
    if (alpha <= 0.01f) return
    var y = startY
    while (y < size.height) {
        val topLeft = Offset(bandX + (band - holeW) / 2f, y)
        drawRoundRect(Color(0xFF2A241A).copy(alpha = alpha), topLeft, Size(holeW, holeH), CornerRadius(1.5.dp.toPx()))
        drawRoundRect(
            color = LegendaryGold.copy(alpha = 0.5f * alpha),
            topLeft = topLeft,
            size = Size(holeW, holeH),
            cornerRadius = CornerRadius(1.5.dp.toPx()),
            style = Stroke(width = 0.8.dp.toPx()),
        )
        y += step
    }
}
