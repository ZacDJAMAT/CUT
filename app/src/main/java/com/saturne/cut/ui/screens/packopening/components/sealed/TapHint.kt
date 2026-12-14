package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.screens.packopening.components.animations.bump
import com.saturne.cut.ui.screens.packopening.components.animations.easeOutCubic
import com.saturne.cut.ui.screens.packopening.components.animations.smoothstep
import kotlinx.coroutines.delay

/** Le sachet doit d'abord se laisser voir : la main n'arrive qu'après ce repos. */
private const val TAP_HINT_DELAY_MS = 900L
private const val TAP_HINT_FADE_IN_MS = 300
/** Un appui complet (enfoncer, relâcher, onde, pause) par période. */
private const val TAP_HINT_PERIOD_MS = 1600

/** Fenêtres de la boucle, en fraction de période : appui, puis onde qui part du doigt. */
private const val PRESS_START = 0f
private const val PRESS_PEAK = 0.18f
private const val PRESS_END = 0.4f
private const val RIPPLE_START = 0.18f
private const val RIPPLE_END = 0.75f

private const val PRESS_SCALE = 0.14f
private val PressDrop = 4.dp

/** Pastille sombre : la main blanche reste lisible sur l'argent clair du sachet. */
private val ChipSize = 52.dp
private val IconSize = 30.dp
private const val CHIP_ALPHA = 0.55f
private const val ICON_ALPHA = 0.9f
private val RippleSpread = 22.dp
private val RippleStroke = 2.dp
private const val RIPPLE_ALPHA = 0.5f

/**
 * Main qui tapote le sachet en lévitation pour montrer qu'il s'approche d'un appui avant la découpe. Sans texte et
 * identique pour tous les packs : elle ne dit rien du contenu. Apparaît après [TAP_HINT_DELAY_MS] quand [visible]
 * devient vrai, disparaît d'un coup quand il redevient faux. Animations réduites : main fixe, sans onde.
 */
@Composable
internal fun TapHint(visible: Boolean, modifier: Modifier = Modifier) {
    val motion = rememberSystemMotionEnabled()
    val alpha = remember { Animatable(0f) }
    val phase = remember { Animatable(0f) }
    LaunchedEffect(visible, motion) {
        alpha.snapTo(0f)
        phase.snapTo(0f)
        if (!visible) return@LaunchedEffect
        delay(TAP_HINT_DELAY_MS)
        if (!motion) {
            alpha.snapTo(1f)
            return@LaunchedEffect
        }
        alpha.animateTo(1f, tween(TAP_HINT_FADE_IN_MS))
        while (true) {
            phase.snapTo(0f)
            phase.animateTo(1f, tween(TAP_HINT_PERIOD_MS, easing = LinearEasing))
        }
    }
    Box(
        modifier
            .size(ChipSize)
            .clearAndSetSemantics {}
            .graphicsLayer { this.alpha = alpha.value }
            .drawBehind { drawTapRipple(phase.value) },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(ChipSize)
                .graphicsLayer {
                    val press = bump(PRESS_START, PRESS_PEAK, PRESS_END, phase.value)
                    scaleX = 1f - PRESS_SCALE * press
                    scaleY = scaleX
                    translationY = PressDrop.toPx() * press
                }
                .drawBehind { drawCircle(SheetColors.Background.copy(alpha = CHIP_ALPHA)) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.TouchApp,
                contentDescription = null,
                tint = SheetColors.OnDark.copy(alpha = ICON_ALPHA),
                modifier = Modifier.size(IconSize),
            )
        }
    }
}

/** Onde de l'appui : un anneau sombre s'élargit depuis le bord de la pastille et s'efface. */
private fun DrawScope.drawTapRipple(phase: Float) {
    val t = smoothstep(RIPPLE_START, RIPPLE_END, phase)
    if (t <= 0f || t >= 1f) return
    val radius = size.minDimension / 2f + RippleSpread.toPx() * easeOutCubic(t)
    drawCircle(
        color = SheetColors.Background.copy(alpha = RIPPLE_ALPHA * (1f - t)),
        radius = radius,
        style = Stroke(width = RippleStroke.toPx()),
    )
}

/**
 * Suit la présence d'un doigt sur l'écran, sans rien consommer (passe initiale) : la main s'efface dès qu'on touche,
 * que ce soit un appui ou un glissement qui tourne le sachet.
 */
internal suspend fun PointerInputScope.watchTouch(onTouch: (Boolean) -> Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        onTouch(true)
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
        } while (event.changes.any { it.pressed })
        onTouch(false)
    }
}
