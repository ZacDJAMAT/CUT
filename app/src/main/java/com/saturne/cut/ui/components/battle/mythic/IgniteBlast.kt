package com.saturne.cut.ui.components.battle.mythic

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import com.saturne.cut.ui.components.battle.effects.CROWN_IMPACT_MILLIS
import com.saturne.cut.ui.components.battle.effects.CROWN_RING_MILLIS
import com.saturne.cut.ui.components.battle.effects.CROWN_WAVE_AGSL
import com.saturne.cut.ui.components.battle.effects.CROWN_WAVE_MILLIS
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow

/** Durée de l'onde de choc, du centre de la carte jusqu'au bord de l'écran. */
private const val BLAST_MILLIS = 1900
private const val BLAST_SECONDS = BLAST_MILLIS / 1000f
/** Au-delà de ce point, l'onde est quasi éteinte : plus de réfraction de l'image. */
private const val REFRACT_END = 0.85f
/** Déformation maximale de l'image au front de l'onde, en px. */
private const val REFRACT_AMPLITUDE_PX = 34f
private const val CROWN_REFRACT_PX = 12f

/**
 * Ondes de choc enflammées en cours : une carte mythique révélée en déclenche une ([fire]) depuis son centre.
 * [IgniteBlastOverlay] la dessine par-dessus le plateau, [heatRefraction] déforme le plateau à son passage.
 * Sans shader (Android 12 et moins, ou source refusée) [shaderOk] est faux : chaque carte dessine alors elle-même son repli Canvas.
 */
@Stable
class IgniteBlastState {
    /** [crownRadius] non nul : couronne dorée d'une légendaire, de cette demi-hauteur de carte ; sinon onde de feu d'une mythique. */
    class Blast(val origin: Offset, val crownRadius: Float? = null) {
        val progress = Animatable(0f)
    }

    val blasts = mutableStateListOf<Blast>()

    /** Position de l'overlay dans la fenêtre : les origines des ondes sont en repère fenêtre, le dessin en repère local. */
    var containerOrigin by mutableStateOf(Offset.Zero)

    internal val blastShader: RuntimeShader? by lazy { createMythicShader(IGNITE_BLAST_AGSL) }
    internal val blastBrush: ShaderBrush? by lazy { createMythicBrush(blastShader) }
    internal val heatShader: RuntimeShader? by lazy { createMythicShader(HEAT_REFRACT_AGSL) }

    internal val crownShader: RuntimeShader? by lazy { createMythicShader(CROWN_WAVE_AGSL) }
    internal val crownBrush: ShaderBrush? by lazy { createMythicBrush(crownShader) }

    val shaderOk: Boolean get() = blastBrush != null
    val crownOk: Boolean get() = crownBrush != null

    /** Lance une onde depuis [origin] (centre de la carte, repère fenêtre). */
    fun fire(origin: Offset) {
        if (shaderOk) blasts += Blast(origin)
    }

    /** Lance la couronne d'une légendaire (voir `Coronation.kt`), de demi-hauteur de carte [cardRadius]. */
    fun fireCrown(origin: Offset, cardRadius: Float) {
        if (crownOk) blasts += Blast(origin, cardRadius)
    }
}

/** Fournie par l'écran de combat ; nulle ailleurs (aperçus, fiches) : les cartes retombent alors sur leur embrasement Canvas. */
val LocalIgniteBlast = staticCompositionLocalOf<IgniteBlastState?> { null }

/** Distance du point [o] au coin le plus éloigné d'un rectangle [w] × [h] : portée qu'il faut à l'onde pour couvrir tout l'écran. */
private fun farthestCorner(o: Offset, w: Float, h: Float): Float =
    max(max(hypot(o.x, o.y), hypot(w - o.x, o.y)), max(hypot(o.x, h - o.y), hypot(w - o.x, h - o.y)))

/** Plein écran, au-dessus du plateau : dessine les ondes en cours et ne capte aucun toucher. */
@Composable
fun IgniteBlastOverlay(state: IgniteBlastState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().onGloballyPositioned { state.containerOrigin = it.positionInRoot() }) {
        state.blasts.forEach { blast -> key(blast) { BlastLayer(state, blast) } }
    }
}

@Composable
private fun BlastLayer(state: IgniteBlastState, blast: IgniteBlastState.Blast) {
    LaunchedEffect(blast) {
        val millis = if (blast.crownRadius == null) BLAST_MILLIS else CROWN_WAVE_MILLIS
        blast.progress.animateTo(1f, tween(millis, easing = LinearEasing))
        state.blasts.remove(blast)
    }
    Box(
        Modifier.fillMaxSize().drawBehind {
            val crown = blast.crownRadius
            val shader = if (crown == null) state.blastShader else state.crownShader
            val brush = if (crown == null) state.blastBrush else state.crownBrush
            val p = blast.progress.value
            if (Build.VERSION.SDK_INT < 33 || shader == null || brush == null || p <= 0f || p >= 1f) return@drawBehind
            val origin = blast.origin - state.containerOrigin
            shader.setFloatUniform("origin", origin.x, origin.y)
            if (crown == null) {
                shader.setFloatUniform("progress", p)
                shader.setFloatUniform("time", p * BLAST_SECONDS)
            } else {
                shader.setFloatUniform("cardR", crown)
                shader.setFloatUniform("time", p * CROWN_WAVE_MILLIS / 1000f)
            }
            shader.setFloatUniform("maxR", farthestCorner(origin, size.width, size.height))
            drawRect(brush)
        },
    )
}

/**
 * Déforme l'image du plateau au passage de l'onde de choc (réfraction façon onde de chaleur). À placer sur le calque qui
 * contient tout le plateau. Sans effet avant Android 13 ou quand aucune onde n'est en cours.
 */
fun Modifier.heatRefraction(state: IgniteBlastState): Modifier {
    if (Build.VERSION.SDK_INT < 33) return this
    return graphicsLayer {
        val shader = state.heatShader
        val blast = state.blasts.firstOrNull()
        val p = blast?.progress?.value ?: 1f
        val crown = blast?.crownRadius
        renderEffect = when {
            shader == null || blast == null || p <= 0f -> null
            crown != null -> crownRefraction(shader, blast.origin - state.containerOrigin, p, crown, size.width, size.height)
            p >= REFRACT_END -> null
            else -> heatEffect(shader, blast.origin - state.containerOrigin, p, size.width, size.height)
        }
    }
}

@RequiresApi(33)
private fun heatEffect(shader: RuntimeShader, origin: Offset, p: Float, w: Float, h: Float): androidx.compose.ui.graphics.RenderEffect {
    val maxR = farthestCorner(origin, w, h)
    val ease = 1f - (1f - p).pow(3)
    val fade = 1f - p / REFRACT_END
    shader.setFloatUniform("origin", origin.x, origin.y)
    shader.setFloatUniform("R", ease * maxR)
    shader.setFloatUniform("w", (0.13f + (0.06f - 0.13f) * p) * maxR + 10f)
    shader.setFloatUniform("amp", REFRACT_AMPLITUDE_PX * fade)
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}

/** La même réfraction, bien plus légère, au passage de l'anneau d'une légendaire. */
@RequiresApi(33)
private fun crownRefraction(shader: RuntimeShader, origin: Offset, p: Float, cardRadius: Float, w: Float, h: Float): androidx.compose.ui.graphics.RenderEffect? {
    val q = (p * CROWN_WAVE_MILLIS - CROWN_IMPACT_MILLIS) / CROWN_RING_MILLIS
    if (q <= 0f || q >= 1f) return null
    shader.setFloatUniform("origin", origin.x, origin.y)
    val start = cardRadius * 1.15f
    shader.setFloatUniform("R", start + (farthestCorner(origin, w, h) - start) * (1f - (1f - q).pow(3)))
    shader.setFloatUniform("w", cardRadius * 0.5f)
    shader.setFloatUniform("amp", CROWN_REFRACT_PX * (1f - q))
    return RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
}
