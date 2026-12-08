package com.saturne.cut.ui.screens.tutorial

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import kotlin.math.cos
import kotlin.math.sin

/** Rythme de la machine à écrire. */
private const val TYPE_CHAR_MS = 18L
private const val REC_BLINK_MS = 700
private const val REC_MIN_ALPHA = 0.2f
private const val REC_DOT_DP = 9f
private const val REEL_TURN_MS = 1400
private const val REEL_SPOKES = 3
private const val FULL_TURN_DEG = 360f
/** Texte « REC » : rouge clair propre au dictaphone (même teinte que la lueur des mythiques, sans en porter le sens). */
private val DictaphoneRec = Color(0xFFFF8A7A)

/** Machine à écrire d'une réplique : [shown] caractères visibles ; [complete] affiche tout (toucher sur le texte). */
@Stable
internal class Typewriter(private val length: Int, start: Int) {
    var shown by mutableIntStateOf(start)
        private set
    val done: Boolean get() = shown >= length

    fun complete() {
        shown = length
    }

    /**
     * Le nombre de caractères suit le temps écoulé, pas le nombre d'images : sur un appareil lent (images sautées), la
     * réplique garde son rythme au lieu de traîner.
     */
    suspend fun run() {
        val from = shown
        var startMs = -1L
        while (shown < length) {
            withFrameMillis { now ->
                if (startMs < 0) startMs = now
                shown = maxOf(shown, minOf(length, from + ((now - startMs) / TYPE_CHAR_MS).toInt()))
            }
        }
    }
}

/** Une machine par réplique ([key]) ; animations réduites : le texte apparaît d'un coup. */
@Composable
internal fun rememberTypewriter(text: String, key: Int, motion: Boolean): Typewriter {
    val typewriter = remember(key, text, motion) { Typewriter(text.length, if (motion) 0 else text.length) }
    LaunchedEffect(typewriter) { typewriter.run() }
    return typewriter
}

/** Voyant d'enregistrement : clignote tant que les animations sont permises, fixe sinon. */
@Composable
internal fun RecLight(motion: Boolean, modifier: Modifier = Modifier) {
    val blink: State<Float>? = if (motion) {
        rememberInfiniteTransition(label = "rec").animateFloat(
            1f, REC_MIN_ALPHA, infiniteRepeatable(tween(REC_BLINK_MS, easing = LinearEasing), RepeatMode.Reverse), label = "recAlpha",
        )
    } else null
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(REC_DOT_DP.dp)) {
            drawCircle(BattleColors.Danger.copy(alpha = blink?.value ?: 1f))
        }
        Spacer(Modifier.width(6.dp))
        Text(
            // Le point reste rouge vif ; le texte, plus clair, garde un contraste lisible (≥ 4.5:1) sur le fond du dictaphone
            stringResource(R.string.tuto_rec), color = DictaphoneRec, fontSize = 12.sp, fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace, letterSpacing = 2.sp,
        )
    }
}

/** Deux bobines reliées par la bande : elles tournent pendant que la réplique s'écrit. Décor seul (pas de sémantique). */
@Composable
internal fun TapeReels(spinning: Boolean, modifier: Modifier = Modifier) {
    val turn: State<Float>? = if (spinning) {
        rememberInfiniteTransition(label = "reels").animateFloat(
            0f, FULL_TURN_DEG, infiniteRepeatable(tween(REEL_TURN_MS, easing = LinearEasing)), label = "reelAngle",
        )
    } else null
    Canvas(modifier) {
        val radius = size.height / 2f - 1.dp.toPx()
        val left = Offset(radius + 1.dp.toPx(), size.height / 2f)
        val right = Offset(size.width - radius - 1.dp.toPx(), size.height / 2f)
        val stroke = 1.5.dp.toPx()
        drawLine(BattleColors.CinemaAmber, left.copy(y = size.height - stroke), right.copy(y = size.height - stroke), stroke)
        val angle = turn?.value ?: 0f
        reel(left, radius, angle, stroke)
        reel(right, radius, angle, stroke)
    }
}

private fun DrawScope.reel(center: Offset, radius: Float, angle: Float, stroke: Float) {
    drawCircle(BattleColors.CinemaSilver, radius, center, style = Stroke(stroke))
    drawCircle(BattleColors.CinemaSilverDark, radius * 0.25f, center)
    rotate(angle, center) {
        repeat(REEL_SPOKES) { i ->
            val a = Math.toRadians((i * FULL_TURN_DEG / REEL_SPOKES).toDouble())
            val end = Offset(center.x + cos(a).toFloat() * radius * 0.8f, center.y + sin(a).toFloat() * radius * 0.8f)
            drawLine(BattleColors.CinemaSilver, center, end, stroke)
        }
    }
}
