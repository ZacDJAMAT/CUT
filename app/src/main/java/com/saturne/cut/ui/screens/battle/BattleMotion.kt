package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.saturne.cut.ui.components.battle.TurnAct
import com.saturne.cut.ui.components.battle.actTitle
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay

/** Secousse de l'écran au claquement du clap : courte, amortie, de faible amplitude. */
private const val CLAP_SHAKE_MS = 350
private const val CLAP_SHAKE_DP = 3.5f
/** Bobine d'acte : projection, brûlure, éclat, titre et règle de l'acte lisibles avant la sortie. */
private const val ACT_REEL_MILLIS = 4500
/** Ticket de tour : descente, arrêt au centre le temps de lire, déchirure, chute en flottant. */
private const val TURN_TICKET_MILLIS = 3000

/** Annonce plein écran au changement de tour : bobine qui brûle pour un acte, ticket sinon. */
internal sealed interface BattleAnnouncement {
    val durationMillis: Int

    /** [title] nomme l'acte, [tagline] dit en une phrase ce qui change dans le jeu. */
    data class Act(val numeral: String, val title: String, val tagline: String) : BattleAnnouncement {
        override val durationMillis = ACT_REEL_MILLIS
    }

    data class Turn(val turn: Int, val maxTurns: Int) : BattleAnnouncement {
        override val durationMillis = TURN_TICKET_MILLIS
    }
}

/** Secousse de l'écran : lue en phase de rendu seulement, elle ne recompose rien. */
internal fun Modifier.clapShake(shake: Animatable<Float, AnimationVector1D>): Modifier = graphicsLayer {
    val progress = shake.value
    if (progress < 1f) {
        val seconds = progress * CLAP_SHAKE_MS / 1000f
        val decay = exp(-7f * seconds)
        val amplitude = CLAP_SHAKE_DP * this.density * decay
        translationX = sin(seconds * 2f * PI.toFloat() * 22f) * amplitude
        translationY = sin(seconds * 2f * PI.toFloat() * 27f + 1f) * amplitude * 0.6f
    }
}

/** Relance la secousse à chaque claquement ([clapBurst] s'incrémente). Sans effet si les animations sont réduites. */
@Composable
internal fun rememberClapShake(clapBurst: Int, motion: Boolean): Animatable<Float, AnimationVector1D> {
    val shake = remember { Animatable(1f) }
    LaunchedEffect(clapBurst) {
        if (clapBurst > 0 && motion) {
            shake.snapTo(0f)
            shake.animateTo(1f, tween(CLAP_SHAKE_MS, easing = LinearEasing))
        }
    }
    return shake
}

/**
 * Annonce du changement de tour, une fois par tour : l'acte d'abord s'il ouvre (bobine), puis toujours le ticket du tour.
 * Rien en mode animations réduites.
 */
@Composable
internal fun rememberTurnAnnouncement(state: BattleTestUiState, motion: Boolean): BattleAnnouncement? {
    var announcedTurn by rememberSaveable { mutableIntStateOf(-1) }
    var announcement by remember { mutableStateOf<BattleAnnouncement?>(null) }
    LaunchedEffect(state.turn, state.replay == null, state.isFinished) {
        if (state.replay == null && !state.isFinished && state.turn >= 1 && announcedTurn != state.turn && motion) {
            announcedTurn = state.turn
            try {
                // Une seule coroutine : chaque annonce attend la fin de la précédente, jamais deux en même temps
                for (next in turnAnnouncements(state.actStart, state.act, state.turn, state.maxTurns)) {
                    announcement = next
                    delay(next.durationMillis.toLong())
                }
            } finally {
                announcement = null
            }
        }
    }
    return announcement
}

/** Bobine d'un acte, titre et phrase issus de [actTitle] (partagés avec le libellé au-dessus du clap). */
private fun actAnnouncement(act: TurnAct): BattleAnnouncement.Act {
    val title = actTitle(act)
    return BattleAnnouncement.Act(title.numeral, title.title, title.tagline)
}

/** Annonces d'un changement de tour, dans l'ordre : l'acte d'abord s'il ouvre, puis toujours le ticket du tour. */
internal fun turnAnnouncements(actStart: Boolean, act: TurnAct, turn: Int, maxTurns: Int): List<BattleAnnouncement> {
    val ticket = BattleAnnouncement.Turn(turn, maxTurns)
    return if (actStart) listOf(actAnnouncement(act), ticket) else listOf(ticket)
}
