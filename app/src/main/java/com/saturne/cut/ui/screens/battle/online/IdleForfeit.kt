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
import androidx.compose.runtime.mutableIntStateOf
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

/** Sans action de jeu pendant ce temps, le compte à rebours d'abandon commence au tour suivant. */
private const val IDLE_SECONDS = 90

private const val COUNTDOWN_SECONDS = 15

private val GlowWidth = 48.dp

/**
 * Inactivité en ligne. [watching] : on n'attend pas l'adversaire, le temps sans action s'accumule ; [plays] change à
 * chaque action de jeu et le remet à zéro ; [over] : le match est fini. Le compte à rebours ne commence qu'au lancement du
 * chrono d'un tour ([clockRunning], tour [turn]), après les animations : un délai atteint en cours de tour attend le
 * suivant. Lueur rouge et décompte ([onWarning]), puis [onForfeit] ; seule une action de jeu l'arrête.
 */
@Composable
internal fun IdleForfeit(
    watching: Boolean, over: Boolean, turn: Int, clockRunning: Boolean, plays: Int, onWarning: () -> Unit, onForfeit: () -> Unit,
) {
    // Secondes sans action : une nouvelle action repart d'un compteur neuf
    val idle = remember(plays) { IntArray(1) }
    var startedTurn by remember { mutableIntStateOf(0) }
    var alertPlays by remember { mutableIntStateOf(-1) }
    var seconds by remember { mutableStateOf<Int?>(null) }
    val warning by rememberUpdatedState(onWarning)
    val forfeit by rememberUpdatedState(onForfeit)
    LaunchedEffect(watching, over, idle) {
        while (watching && !over) {
            delay(1_000)
            idle[0]++
        }
    }
    LaunchedEffect(turn, clockRunning) {
        if (clockRunning && turn != startedTurn) {
            startedTurn = turn
            if (idle[0] >= IDLE_SECONDS) alertPlays = plays
        }
    }
    val alert = !over && alertPlays == plays
    LaunchedEffect(alert) {
        seconds = null
        if (!alert) return@LaunchedEffect
        warning()
        for (left in COUNTDOWN_SECONDS downTo 1) {
            seconds = left
            delay(1_000)
        }
        forfeit()
    }
    seconds?.takeIf { alert }?.let { RedWarning(it) }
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
