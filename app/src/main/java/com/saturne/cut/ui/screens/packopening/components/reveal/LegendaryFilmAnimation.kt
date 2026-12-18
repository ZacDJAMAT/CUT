package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.saturne.cut.domain.model.CutCardModel
import com.saturne.cut.ui.components.LegendaryRevealState
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelScroller
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Délai maximal entre deux appuis pour qu'ils comptent comme une rafale de trois. */
internal const val SKIP_TAP_WINDOW_MS = 700L
internal const val SKIP_TAP_COUNT = 3

/** État de la pellicule plein écran d'une carte légendaire (ou mythique). */
@Stable
internal class LegendaryFilmAnimation(val card: CutCardModel, private val scope: CoroutineScope) {
    /** La carte démarre vide dès la première frame, pour ne rien dévoiler avant la séquence. */
    var revealState by mutableStateOf(LegendaryRevealState(playVideo = false))

    /** Vrai pendant la partie « épique » (carte qui tourne, en doré) qui suit la pellicule plein écran. */
    var intro by mutableStateOf(false)

    var filmActive by mutableStateOf(true)

    /** Zoom de la caméra sur la pellicule : 0 = carte entière, 1 = la bobine remplit la largeur de l'écran. */
    val filmProgress = Animatable(0f)

    /** 0 = carte masquée par la lumière, 1 = dévoilée : la lumière s'efface au début du dézoom de la pellicule. */
    val glowReveal = Animatable(0f)

    val scroller = ReelScroller()

    /** Complété par trois appuis rapides (ou le bouton « PASSER ») : on saute directement à la séquence épique. */
    val skip = CompletableDeferred<Unit>()

    private val skipTaps = TripleTapDetector()

    suspend fun zoomIn() {
        filmProgress.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
    }

    /** Dézoom vers la carte, la lumière s'effaçant en même temps (plus vite si on a sauté la pellicule). */
    suspend fun zoomOut(fast: Boolean) {
        scope.launch { glowReveal.animateTo(1f, tween(if (fast) 350 else 800, easing = FastOutSlowInEasing)) }
        filmProgress.animateTo(0f, tween(if (fast) 350 else 900, easing = FastOutSlowInEasing))
    }

    /** Retour instantané à la carte dévoilée, sans dézoom visible (l'écran est noir). */
    suspend fun cutToCard() {
        glowReveal.snapTo(1f)
        filmProgress.snapTo(0f)
    }

    fun registerSkipTap(nowMs: Long) {
        if (skipTaps.register(nowMs)) skip.complete(Unit)
    }
}

/** Compte les appuis rapprochés : vrai dès le troisième appui d'une même rafale. */
internal class TripleTapDetector {
    private var count = 0
    private var lastTapMs = 0L

    fun register(nowMs: Long): Boolean {
        count = if (nowMs - lastTapMs <= SKIP_TAP_WINDOW_MS) count + 1 else 1
        lastTapMs = nowMs
        return count >= SKIP_TAP_COUNT
    }
}
