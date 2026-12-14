package com.saturne.cut.ui.screens.tutorial

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleColors

/** Voile autour des trous : assez sombre pour isoler la cible, assez clair pour garder le plateau lisible. */
private const val VEIL_ALPHA = 0.62f

/** Sans trou (explication générale, résultat de la partie) : voile léger, le plateau reste le décor. */
private const val VEIL_LIGHT_ALPHA = 0.35f
private const val VEIL_FADE_MS = 250
private const val HOLE_CORNER_DP = 12f
private const val OUTLINE_WIDTH_DP = 2f
private const val OUTLINE_PULSE_MS = 900
private const val OUTLINE_MIN_ALPHA = 0.35f

/**
 * Voile du tutoriel : l'écran assombri, percé des [holes] (remplissage pair-impair), avec un contour doré qui pulse
 * (fixe si les animations sont réduites). Purement visuel : il ne reçoit aucun toucher (voir [TouchBlockers]).
 * [shown] : le voile n'apparaît que pendant qu'une réplique est dite.
 */
@Composable
internal fun SpotlightOverlay(
    holes: List<HoleRect>,
    shown: Boolean,
    motion: Boolean,
    modifier: Modifier = Modifier,
    outlined: Boolean = true,
) {
    val target = when {
        !shown -> 0f
        holes.isEmpty() -> VEIL_LIGHT_ALPHA
        else -> VEIL_ALPHA
    }
    val veil by animateFloatAsState(target, tween(if (motion) VEIL_FADE_MS else 0), label = "veil")
    // Pas de voile, pas de pulsation : aucune image à redessiner pendant que le calque est éteint
    val pulse = if (motion && outlined && veil > 0f) {
        rememberInfiniteTransition(label = "outline").animateFloat(
            OUTLINE_MIN_ALPHA, 1f, infiniteRepeatable(tween(OUTLINE_PULSE_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "outlineAlpha",
        )
    } else null
    Canvas(modifier.fillMaxSize()) {
        if (veil <= 0f) return@Canvas
        val corner = CornerRadius(HOLE_CORNER_DP.dp.toPx())
        val rounded = holes.map { h ->
            RoundRect(h.left.dp.toPx(), h.top.dp.toPx(), h.right.dp.toPx(), h.bottom.dp.toPx(), corner)
        }
        val path = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(Offset.Zero, size))
            rounded.forEach { addRoundRect(it) }
        }
        drawPath(path, Color.Black.copy(alpha = veil))
        if (!outlined) return@Canvas
        // Lu ici, à la phase de dessin : la pulsation ne recompose rien
        val outline = (pulse?.value ?: 1f) * (veil / VEIL_ALPHA).coerceAtMost(1f)
        rounded.forEach { r ->
            drawPath(Path().apply { addRoundRect(r) }, BattleColors.Gold.copy(alpha = outline), style = Stroke(OUTLINE_WIDTH_DP.dp.toPx()))
        }
    }
}

/** Rectangles qui avalent tous les touchers : posés sur le complément des trous. Un glisser commencé dans un trou continue. */
@Composable
internal fun TouchBlockers(blockers: List<HoleRect>) {
    blockers.forEach { b ->
        Box(
            Modifier
                .offset(b.left.dp, b.top.dp)
                .size(b.width.dp, b.height.dp)
                .pointerInput(Unit) {
                    awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
                },
        )
    }
}
