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
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlinx.coroutines.delay

/** Secousse de l'écran au claquement du clap : courte, amortie, de faible amplitude. */
private const val CLAP_SHAKE_MS = 350
private const val CLAP_SHAKE_DP = 3.5f
private const val LAST_DAY_BANNER_MILLIS = 700L
private const val ACT_BANNER_MILLIS = 1800L

/** Un acte annoncé en plein écran : titre doré et sous-titre. */
internal data class ActBanner(val title: String, val subtitle: String)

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

/** Vrai pendant l'annonce plein écran du dernier jour, une seule fois par tour (ignorée si animations réduites). */
@Composable
internal fun rememberLastDayBannerVisible(state: BattleTestUiState, motion: Boolean): Boolean {
    var bannerTurn by rememberSaveable { mutableIntStateOf(-1) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state.turn, state.lastDay, state.replay == null, state.isFinished) {
        if (state.lastDay && state.replay == null && !state.isFinished && bannerTurn != state.turn && motion) {
            bannerTurn = state.turn
            try { visible = true; delay(LAST_DAY_BANNER_MILLIS) } finally { visible = false }
        }
    }
    return visible
}

/** Annonce d'acte au début des Tours 1, 3 et 6, une fois par tour : null quand rien ne s'affiche. */
@Composable
internal fun rememberActBanner(state: BattleTestUiState, motion: Boolean): ActBanner? {
    var bannerTurn by rememberSaveable { mutableIntStateOf(-1) }
    var banner by remember { mutableStateOf<ActBanner?>(null) }
    LaunchedEffect(state.turn, state.replay == null, state.isFinished) {
        if (state.replay == null && !state.isFinished && bannerTurn != state.turn && motion) {
            val (title, subtitle) = when (state.turn) {
                1 -> "ACTE I" to "PRÉPARATION"
                3 -> "ACTE II" to "COMBAT"
                6 -> "ACTE III" to "LE CLIMAX"
                else -> null to null
            }
            if (title != null && subtitle != null) {
                bannerTurn = state.turn
                try {
                    banner = ActBanner(title, subtitle)
                    delay(ACT_BANNER_MILLIS)
                } finally {
                    banner = null
                }
            }
        }
    }
    return banner
}
