package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.util.lerp

/** Vitesse maximale entre deux infos, en images de pellicule par seconde. */
private const val MAX_SPEED = 80f
/** Vitesse en passant devant une info. */
private const val SLOW_SPEED = 2f
/** Distance (en images) à laquelle on est au ralenti complet / à laquelle on commence à ralentir. */
private const val NEAR_FRAMES = 1.5f
private const val FAR_FRAMES = 20f
/** Distance (en images) à laquelle l'info « frappe » : quand son texte atteint son zoom maximal, juste avant le milieu. */
private const val NEAR_TRIGGER_FRAMES = 0.6f
/** Distance (en images) à laquelle l'info entre dans l'écran par le haut : son texte apparaît. */
private const val APPEAR_FRAMES = 2.2f
/** Sortie de la dernière info : distance à parcourir (elle doit quitter l'écran), accélération et vitesse max. */
private const val EXIT_FRAMES = 3.5f
private const val EXIT_ACCELERATION = 25f
private const val EXIT_MAX_SPEED = 14f
/** Distance parcourue après l'info avant de passer à la suivante. */
private const val LEAVE_FRAMES = 1.5f
/**
 * Accélération (images/s²) au départ et après chaque info, atteinte progressivement sur ACCELERATION_RAMP_S secondes
 * pour que la pellicule décolle en douceur ; décélération finale (images/s²).
 */
private const val ACCELERATION = 30f
private const val ACCELERATION_RAMP_S = 1.2f

/**
 * Défilement de la pellicule, intégré image par image. La vitesse est bornée par une fonction lisse de la distance
 * à la prochaine info : le freinage est donc exactement calqué sur la position (on arrive toujours au ralenti
 * devant l'info), alors que l'accélération, elle, est limitée pour ne jamais être brusque.
 */
@Stable
class ReelScroller {
    /** Position en nombre d'images : l'image k est centrée quand position == k. */
    var position by mutableFloatStateOf(0f)
        private set

    /** Vitesse actuelle en images par seconde. */
    var speed by mutableFloatStateOf(0f)
        private set

    /**
     * Fait défiler jusqu'à dépasser l'image [frame] ; [onAppear] est appelé quand elle entre dans l'écran par le haut
     * (son texte devient visible : confettis), [onNear] quand son texte atteint son zoom maximal (vibration)
     * et [onCenter] quand elle passe au milieu.
     */
    suspend fun passInfo(frame: Float, onAppear: () -> Unit, onNear: () -> Unit, onCenter: () -> Unit) {
        var appeared = false
        var near = false
        var centered = false
        var accelerationTime = 0f
        var last = withFrameNanos { it }
        while (position < frame + LEAVE_FRAMES) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now

            val distance = frame - position
            if (!appeared && distance <= APPEAR_FRAMES) {
                appeared = true
                onAppear()
            }
            if (!near && distance <= NEAR_TRIGGER_FRAMES) {
                near = true
                onNear()
            }
            val ceiling = if (distance > 0f) {
                lerp(SLOW_SPEED, MAX_SPEED, smoothstep(NEAR_FRAMES, FAR_FRAMES, distance))
            } else SLOW_SPEED
            // L'accélération repart de zéro après chaque info et monte en douceur
            accelerationTime = if (distance > 0f) accelerationTime + dt else 0f
            val acceleration = ACCELERATION * smoothstep(0f, ACCELERATION_RAMP_S, accelerationTime)
            speed = minOf(speed + acceleration * dt, ceiling)
            position += speed * dt

            if (!centered && position >= frame) {
                centered = true
                onCenter()
            }
        }
    }

    /**
     * Après la dernière info : continue d'avancer en accélérant pour la faire sortir de l'écran par le bas
     * (elle ne reste jamais figée), puis ralentit jusqu'à l'arrêt sur des images vides.
     */
    suspend fun flyOut(lastFrame: Float) {
        var last = withFrameNanos { it }
        var elapsed = 0f
        while (position < lastFrame + EXIT_FRAMES) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            elapsed += dt
            val acceleration = EXIT_ACCELERATION * smoothstep(0f, 0.5f, elapsed)
            speed = minOf(speed + acceleration * dt, EXIT_MAX_SPEED)
            position += speed * dt
        }
    }

    /**
     * Continue de défiler à vitesse constante, sans jamais s'arrêter, jusqu'à l'annulation de la coroutine
     * (la pellicule ne doit pas se figer avant la fin du dézoom).
     */
    suspend fun coast() {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            position += speed * ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
        }
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
