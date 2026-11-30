package com.saturne.cut.ui.screens.packopening.components.animations.legendary

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.atan2

/**
 * Orientation du téléphone normalisée dans [-1, 1], lissée et sans dérive.
 *
 * - [roll]  : rotation gauche/droite (autour de l'axe vertical de l'écran) → parallaxe horizontale.
 * - [pitch] : rotation haut/bas (autour de l'axe horizontal de l'écran)   → parallaxe verticale.
 *
 * Les valeurs sont des `State` : à lire UNIQUEMENT dans une phase de rendu
 * (`Modifier.graphicsLayer { }`, `drawBehind { }`) pour ne jamais déclencher de recomposition.
 *
 * Principe : `TYPE_ROTATION_VECTOR` (fusion gyro + accéléromètre + magnétomètre, orientation absolue sans
 * dérive ; repli sur `TYPE_GAME_ROTATION_VECTOR`). On mesure la rotation RELATIVE à une pose de référence
 * (la première pose reçue après chaque reprise), ce qui évite le blocage de cardan de `getOrientation()`
 * quand le téléphone est tenu à la verticale. Un recentrage très lent ramène la référence vers la pose
 * courante, puis un filtre passe-bas (lerp) lisse le tout. La saturation (clamp) borne l'amplitude.
 *
 * Le listener n'est enregistré qu'entre [start] et [stop] (pilotés par [rememberGyroscopeParallax]).
 * Conçu pour un écran en portrait.
 */
@Stable
class GyroscopeParallaxState internal constructor(
    private val sensorManager: SensorManager?,
    private val maxTiltRad: Float,
    private val smoothing: Float,
    private val recenter: Float,
) : SensorEventListener {

    private val sensor: Sensor? = sensorManager?.let {
        it.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: it.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
    }

    private val rollState = mutableFloatStateOf(0f)
    private val pitchState = mutableFloatStateOf(0f)

    /** Gauche/droite, [-1, 1]. */
    val roll: Float get() = rollState.floatValue

    /** Haut/bas, [-1, 1]. */
    val pitch: Float get() = pitchState.floatValue

    /** Vrai si un capteur de rotation est disponible (sinon la parallaxe reste à 0, l'écran reste valide). */
    val isAvailable: Boolean get() = sensor != null

    private var registered = false
    private var hasReference = false
    private val reference = FloatArray(9)
    private val current = FloatArray(9)
    private val quaternion = FloatArray(4)

    // Décalages de recentrage (en radians) appliqués aux angles bruts.
    private var turnOffset = 0f
    private var nodOffset = 0f

    fun start() {
        if (registered || sensor == null) return
        registered = sensorManager?.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME) == true
    }

    fun stop() {
        if (!registered) return
        sensorManager?.unregisterListener(this)
        registered = false
        // Nouvelle pose de référence à la reprise ; les valeurs lissées reviennent doucement vers 0.
        hasReference = false
        turnOffset = 0f
        nodOffset = 0f
    }

    /** Fait de la pose actuelle la pose neutre. */
    fun recalibrate() {
        hasReference = false
    }

    override fun onSensorChanged(event: SensorEvent) {
        val values = event.values
        val vector = if (values.size > 4) {
            // Certains appareils renvoient 5 valeurs ; getRotationMatrixFromVector en accepte 3 ou 4.
            System.arraycopy(values, 0, quaternion, 0, 4)
            quaternion
        } else {
            values
        }
        SensorManager.getRotationMatrixFromVector(current, vector)

        if (!hasReference) {
            System.arraycopy(current, 0, reference, 0, 9)
            hasReference = true
            turnOffset = 0f
            nodOffset = 0f
        }

        // Rotation relative R = referenceᵀ · current, puis extraction des deux angles utiles.
        val turn = atan2(relative(0, 2), relative(2, 2)) // autour de l'axe Y de l'écran
        val nod = atan2(relative(2, 1), relative(1, 1))  // autour de l'axe X de l'écran

        val dTurn = wrap(turn - turnOffset)
        val dNod = wrap(nod - nodOffset)
        // Recentrage lent : une inclinaison tenue longtemps redevient peu à peu le neutre.
        turnOffset = wrap(turnOffset + dTurn * recenter)
        nodOffset = wrap(nodOffset + dNod * recenter)

        val targetRoll = (dTurn / maxTiltRad).coerceIn(-1f, 1f)
        val targetPitch = (dNod / maxTiltRad).coerceIn(-1f, 1f)
        rollState.floatValue += (targetRoll - rollState.floatValue) * smoothing
        pitchState.floatValue += (targetPitch - pitchState.floatValue) * smoothing
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    /** (referenceᵀ · current)[row][col] pour des matrices 3×3 row-major. */
    private fun relative(row: Int, col: Int): Float {
        var sum = 0f
        for (k in 0..2) sum += reference[k * 3 + row] * current[k * 3 + col]
        return sum
    }

    private fun wrap(angle: Float): Float {
        var a = angle
        val twoPi = (2 * PI).toFloat()
        while (a > PI) a -= twoPi
        while (a < -PI) a += twoPi
        return a
    }
}

/**
 * Crée un [GyroscopeParallaxState] lié au cycle de vie : écoute active uniquement en `RESUMED`,
 * désenregistrement immédiat sur `ON_PAUSE` et à la sortie de la composition (aucune fuite).
 *
 * @param maxTiltDegrees inclinaison (depuis la pose neutre) qui correspond à une valeur de ±1.
 * @param smoothing facteur de lerp par échantillon capteur (≈ 0.08 : mouvement fluide et organique).
 * @param recenter vitesse du recentrage lent de la pose neutre (0 = jamais).
 */
@Composable
fun rememberGyroscopeParallax(
    maxTiltDegrees: Float = 35f,
    smoothing: Float = 0.08f,
    recenter: Float = 0.002f,
): GyroscopeParallaxState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember(context, maxTiltDegrees, smoothing, recenter) {
        val manager = context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        GyroscopeParallaxState(
            sensorManager = manager,
            maxTiltRad = Math.toRadians(maxTiltDegrees.toDouble()).toFloat(),
            smoothing = smoothing,
            recenter = recenter,
        )
    }
    DisposableEffect(lifecycleOwner, state) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> state.start()
                Lifecycle.Event.ON_PAUSE -> state.stop()
                else -> Unit
            }
        }
        // Rejoue les événements déjà passés : si l'écran est déjà RESUMED, ON_RESUME est livré tout de suite.
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            state.stop()
        }
    }
    return state
}
