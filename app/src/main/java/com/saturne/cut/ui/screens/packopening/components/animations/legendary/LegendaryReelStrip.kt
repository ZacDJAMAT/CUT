package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.saturne.cut.ui.screens.packopening.components.animations.smoothstep
import com.saturne.cut.R
import com.saturne.cut.domain.model.LegendaryInfoItem
import com.saturne.cut.ui.components.LegendaryRevealState
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Dimensions de la bobine dans CutCard (240x436 dp) : 12 dp de perforations de chaque côté d'une affiche 196x294. */
val ReelWidth = 220.dp
val ReelHeight = 302.dp
internal val PerforationWidth = 12.dp

/** Décalage vertical du centre de la bobine par rapport au centre de la carte. */
val ReelCenterOffsetY = 9.dp

/** Une image de pellicule = 156 dp, soit exactement 13 pas de perforation de 12 dp (défilement sans raccord). */
internal val FrameHeight = 156.dp
internal val FrameGap = 12.dp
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
