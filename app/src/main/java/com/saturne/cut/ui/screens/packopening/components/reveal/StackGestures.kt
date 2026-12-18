package com.saturne.cut.ui.screens.packopening.components.reveal

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Inclinaison maximale du paquet, en degrés. */
internal const val MAX_TILT_DEGREES = 65f
private const val TILT_PER_DRAG_PX = 0.12f

/** Au-delà de cette inclinaison, un appui n'éjecte pas la carte. */
private const val TAP_MAX_TILT_DEGREES = 10f
private const val SWIPE_MIN_VELOCITY = 800f

/** Durées d'éjection : plus lente pour un doublon, le temps de lire son badge. */
private const val DUPLICATE_EJECT_MS = 400
private const val TAP_EJECT_MS = 100
private const val SWIPE_EJECT_MS = 150
private const val AUTO_EJECT_MS = 200

/** Marge au-delà du bord de l'écran où la carte éjectée termine sa course. */
private const val EJECT_OVERSHOOT_PX = 100f

/** Rotation du paquet sur l'axe Y, pilotée par le glissement horizontal. */
@Stable
internal class StackTilt {
    val rotationY = Animatable(0f)

    /** Rotation ramenée à -1..1. */
    val fraction: Float get() = rotationY.value / MAX_TILT_DEGREES

    /** Remet le paquet de face. */
    fun settle(scope: CoroutineScope) {
        scope.launch { rotationY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 150f)) }
    }

    fun dragBy(scope: CoroutineScope, dragX: Float) {
        scope.launch {
            rotationY.snapTo((rotationY.value + dragX * TILT_PER_DRAG_PX).coerceIn(-MAX_TILT_DEGREES, MAX_TILT_DEGREES))
        }
    }
}

/** Éjection hors de l'écran de la carte du dessus. */
@Stable
internal class CardEjection {
    val offsetX = Animatable(0f)
    var isEjecting by mutableStateOf(false)
        private set

    fun launch(scope: CoroutineScope, targetX: Float, durationMs: Int, onDone: () -> Unit) {
        isEjecting = true
        scope.launch {
            offsetX.animateTo(targetX, tween(durationMs, easing = FastOutSlowInEasing))
            onDone()
        }
    }

    /** Saut automatique (bouton « PASSER ») : les cartes partent vite, toutes vers la gauche. */
    suspend fun autoEject(screenWidthPx: Float, onDone: () -> Unit) {
        isEjecting = true
        offsetX.animateTo(offscreenX(screenWidthPx, toRight = false), tween(AUTO_EJECT_MS, easing = FastOutLinearInEasing))
        onDone()
    }
}

private fun offscreenX(screenWidthPx: Float, toRight: Boolean): Float =
    if (toRight) screenWidthPx + EJECT_OVERSHOOT_PX else -screenWidthPx - EJECT_OVERSHOOT_PX

/**
 * Réactions de la pile aux appuis et aux glissements : éjection de la carte, ou saut de la pellicule légendaire.
 * Les valeurs passées au constructeur sont celles de la composition qui l'a créée.
 */
internal class StackInteractions(
    private val pack: BoosterPackResult,
    private val currentIndex: Int,
    private val controller: CardRevealController,
    private val tilt: StackTilt,
    private val scope: CoroutineScope,
    private val screenWidthPx: Float,
    private val duplicateRewards: Map<String, Int>,
    private val isAutoSkipping: Boolean,
    private val onCardTapOrSwipe: () -> Unit,
) {
    private val hasCard get() = currentIndex < pack.cards.size

    /** Pendant l'animation (pellicule comprise) ou le saut automatique, le paquet ne doit pas bouger. */
    val canDrag: Boolean get() = !isAutoSkipping && !controller.isAnimating

    fun onTap() {
        // Pendant la pellicule légendaire : 3 appuis rapides = on saute à la séquence épique
        if (controller.isInFilmPhase) {
            controller.legendary?.registerSkipTap(SystemClock.uptimeMillis())
            return
        }
        if (!canDrag) return
        // Éjection permise UNIQUEMENT si le paquet est quasiment de face et non en cours d'éjection
        if (abs(tilt.rotationY.value) >= TAP_MAX_TILT_DEGREES || !hasCard || controller.ejection.isEjecting) return
        tilt.settle(scope)
        eject(toRight = false, normalDurationMs = TAP_EJECT_MS)
    }

    fun onDragEnd(velocityX: Float) {
        // On remet systématiquement le paquet de face dès qu'on relâche
        tilt.settle(scope)
        if (abs(velocityX) > SWIPE_MIN_VELOCITY && hasCard && !controller.ejection.isEjecting && canDrag) {
            eject(toRight = velocityX > 0, normalDurationMs = SWIPE_EJECT_MS)
        }
    }

    fun onDragCancel() = tilt.settle(scope)

    fun dragBy(dragX: Float) = tilt.dragBy(scope, dragX)

    private fun eject(toRight: Boolean, normalDurationMs: Int) {
        val isDuplicate = pack.cards[currentIndex].id in duplicateRewards
        val durationMs = if (isDuplicate) DUPLICATE_EJECT_MS else normalDurationMs
        controller.ejection.launch(scope, offscreenX(screenWidthPx, toRight), durationMs, onCardTapOrSwipe)
    }
}

/** Glissement horizontal : incline le paquet, et éjecte la carte si on la lance assez vite. */
internal suspend fun PointerInputScope.detectStackDrags(interactions: StackInteractions) {
    val velocityTracker = VelocityTracker()
    detectDragGestures(
        onDragStart = { velocityTracker.resetTracking() },
        onDragEnd = { interactions.onDragEnd(velocityTracker.calculateVelocity().x) },
        onDragCancel = { interactions.onDragCancel() },
        onDrag = { change, dragAmount ->
            if (!interactions.canDrag) return@detectDragGestures
            change.consume()
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            interactions.dragBy(dragAmount.x)
        }
    )
}

/** Signale chaque passage entre « au moins un doigt posé » et « aucun doigt », avant les autres gestes. */
internal fun Modifier.onPressedChange(isPressed: () -> Boolean, onChange: (Boolean) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val down = event.changes.any { it.pressed }
                if (isPressed() != down) onChange(down)
            }
        }
    }
