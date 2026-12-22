package com.saturne.cut.ui.screens.battle.online

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.R
import com.saturne.cut.ui.components.battle.BattleColors
import kotlinx.coroutines.delay

private val GlowWidth = 48.dp

private const val MILLIS_PER_SECOND = 1_000L

/**
 * Alerte d'inactivité en ligne. Le compteur vit dans le ViewModel ([IdleClock]) : cet écran signale seulement l'ouverture du
 * chrono d'un tour ([clockRunning], tour [turn] : [onClockOpened]) et affiche l'alerte levée ([alertAtMillis], horloge de
 * l'appareil) ; son décompte se recale sur cet instant, il ne repart donc pas de zéro quand l'écran est recréé. Lueur rouge
 * et décompte ([onWarning]), puis [onForfeit] ; seul un geste de jeu arrête l'alerte. [over] : le match est fini.
 */
@Composable
internal fun IdleForfeit(
    over: Boolean, turn: Int, clockRunning: Boolean, alertAtMillis: Long?, onClockOpened: (Int) -> Unit, onWarning: () -> Unit,
    onForfeit: () -> Unit,
) {
    var seconds by remember { mutableStateOf<Int?>(null) }
    val warning by rememberUpdatedState(onWarning)
    val forfeit by rememberUpdatedState(onForfeit)
    val opened by rememberUpdatedState(onClockOpened)
    LaunchedEffect(turn, clockRunning) {
        if (clockRunning) opened(turn)
    }
    val alertStart = alertAtMillis.takeUnless { over }
    LaunchedEffect(alertStart) {
        seconds = null
        if (alertStart == null) return@LaunchedEffect
        warning()
        while (true) {
            val leftMillis = alertStart + IDLE_COUNTDOWN_MILLIS - System.currentTimeMillis()
            if (leftMillis <= 0) break
            val left = ((leftMillis + MILLIS_PER_SECOND - 1) / MILLIS_PER_SECOND).toInt()
            seconds = left
            // Jusqu'à la seconde suivante du décompte
            delay(leftMillis - (left - 1) * MILLIS_PER_SECOND)
        }
        forfeit()
    }
    seconds?.takeIf { alertStart != null }?.let { RedWarning(it) }
}

/** Lueur rouge qui pulse tout autour de l'écran, texte en haut ; aucun toucher n'est arrêté. */
@Composable
private fun RedWarning(seconds: Int) {
    val pulse = rememberInfiniteTransition(label = "inactivité").animateFloat(
        0.35f, 0.9f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "lueur",
    )
    Box(
        Modifier.fillMaxSize().drawBehind {
            val glow = BattleColors.Danger.copy(alpha = pulse.value)
            val fade = listOf(glow, Color.Transparent)
            val w = GlowWidth.toPx()
            drawRect(Brush.verticalGradient(fade, 0f, w), size = Size(size.width, w))
            drawRect(Brush.verticalGradient(fade, size.height, size.height - w), Offset(0f, size.height - w), Size(size.width, w))
            drawRect(Brush.horizontalGradient(fade, 0f, w), size = Size(w, size.height))
            drawRect(Brush.horizontalGradient(fade, size.width, size.width - w), Offset(size.width - w, 0f), Size(w, size.height))
        },
    ) {
        Text(
            stringResource(R.string.online_idle_countdown, seconds),
            color = BattleColors.OnDark, fontSize = 18.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp)
                .background(BattleColors.Ink.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}
