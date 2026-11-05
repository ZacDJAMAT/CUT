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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay

/** Secousse de l'écran au claquement du clap : courte, amortie, de faible amplitude. */
private const val CLAP_SHAKE_MS = 350
private const val CLAP_SHAKE_DP = 3.5f
private const val LAST_DAY_BANNER_MILLIS = 700L
/** Bobine d'acte : allumage, brûlure, titre. */
private const val ACT_REEL_MILLIS = 1100
/** Ticket de tour : descente, arrêt au centre le temps de lire, déchirure, chute en flottant. */
private const val TURN_TICKET_MILLIS = 3000

/** Annonce plein écran au changement de tour : bobine qui brûle pour un acte, ticket sinon. */
internal sealed interface BattleAnnouncement {
    val durationMillis: Int

    data class Act(val numeral: String, val subtitle: String) : BattleAnnouncement {
        override val durationMillis = ACT_REEL_MILLIS
    }

    data class Turn(val turn: Int, val maxTurns: Int) : BattleAnnouncement {
        override val durationMillis = TURN_TICKET_MILLIS
    }
}

/** Ce qui s'affiche par-dessus l'écran au changement de tour : l'annonce, puis le dernier jour s'il y a lieu. */
internal data class TurnOverlay(val announcement: BattleAnnouncement? = null, val lastDay: Boolean = false)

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
 * Annonce du changement de tour, une fois par tour : un acte joue la bobine, les autres tours le ticket.
 * Au dernier jour, le bandeau « dernier jour » prend le relais après l'annonce. Rien en mode animations réduites.
 */
@Composable
internal fun rememberTurnOverlay(state: BattleTestUiState, motion: Boolean): TurnOverlay {
    var announcedTurn by rememberSaveable { mutableIntStateOf(-1) }
    var overlay by remember { mutableStateOf(TurnOverlay()) }
    LaunchedEffect(state.turn, state.lastDay, state.replay == null, state.isFinished) {
        if (state.replay == null && !state.isFinished && state.turn >= 1 && announcedTurn != state.turn && motion) {
            announcedTurn = state.turn
            try {
                // Une seule coroutine : chaque annonce attend la fin de la précédente, jamais deux en même temps
                for (announcement in turnAnnouncements(state.actStart, state.act, state.turn, state.maxTurns)) {
                    overlay = TurnOverlay(announcement = announcement)
                    delay(announcement.durationMillis.toLong())
                }
                if (state.lastDay) {
                    overlay = TurnOverlay(lastDay = true)
                    delay(LAST_DAY_BANNER_MILLIS)
                }
            } finally {
                overlay = TurnOverlay()
            }
        }
    }
    return overlay
}

/** Titres de la bobine pour chaque acte. */
private fun actAnnouncement(act: TurnAct): BattleAnnouncement.Act = when (act) {
    TurnAct.PREPARATION -> BattleAnnouncement.Act("ACTE I", "PRÉPARATION")
    TurnAct.COMBAT -> BattleAnnouncement.Act("ACTE II", "COMBAT")
    TurnAct.LAST_DAY -> BattleAnnouncement.Act("ACTE III", "LE CLIMAX")
}

/** Annonces d'un changement de tour, dans l'ordre : l'acte d'abord s'il ouvre, puis toujours le ticket du tour. */
internal fun turnAnnouncements(actStart: Boolean, act: TurnAct, turn: Int, maxTurns: Int): List<BattleAnnouncement> {
    val ticket = BattleAnnouncement.Turn(turn, maxTurns)
    return if (actStart) listOf(actAnnouncement(act), ticket) else listOf(ticket)
}
