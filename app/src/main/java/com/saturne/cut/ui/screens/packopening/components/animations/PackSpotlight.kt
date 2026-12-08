package com.saturne.cut.ui.screens.packopening.components.animations

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.saturne.cut.ui.components.battle.mythic.createMythicShader

/**
 * Couleurs du projecteur qui éclaire le sachet ouvert : cœur presque blanc, halo, et deux teintes de rayons. Champs
 * fixes (et non une liste) pour passer tels quels en uniformes de shader.
 */
@Immutable
data class PackLightColors(val core: Color, val glow: Color, val rayA: Color, val rayB: Color)

/**
 * Moyens de dessin du projecteur, créés une fois pour l'écran et partagés par les packs successifs : le shader AGSL
 * (API 33+, null sinon ou s'il est refusé) ou le repli Canvas. Les couleurs d'un pack ne sont posées que lorsqu'elles
 * changent (autres uniformes), au premier dessin qui les reçoit.
 *
 * Allocations : aucune par image avec le shader ; avec le repli, aucun pinceau par image, mais les dégradés du pack
 * sont reconstruits une fois à chaque changement de couleurs.
 */
@Stable
internal class PackSpotlight(private val shader: PackSpotlightShader?) {
    private val fallback = if (shader == null) SpotlightFallbackPaint() else null
    private var applied: FloatArray? = null

    fun DrawScope.draw(uniforms: FloatArray, time: Float, strength: Float, rise: Float, lamp: Offset, target: Offset, halfWidth: Float) {
        if (uniforms !== applied) {
            if (Build.VERSION.SDK_INT >= 33) shader?.setColors(uniforms)
            fallback?.setColors(uniforms)
            applied = uniforms
        }
        if (Build.VERSION.SDK_INT >= 33 && shader != null) {
            with(shader) { draw(time, strength, rise, lamp, target, halfWidth) }
        } else {
            fallback?.run { draw(time, strength, rise, lamp, target, halfWidth) }
        }
    }
}

/**
 * Projecteur unique du processus. Le calque du sachet quitte la composition entre deux packs (pendant la révélation
 * et le bilan) : un simple `remember` recompilerait le shader à chaque pack. Utilisé uniquement sur le fil principal,
 * et ses couleurs sont reposées à chaque nouveau pack.
 */
private val SharedSpotlight: PackSpotlight by lazy {
    val shader = if (Build.VERSION.SDK_INT >= 33) createMythicShader(PACK_SPOTLIGHT_AGSL)?.let { PackSpotlightShader(it) } else null
    PackSpotlight(shader)
}

/** Projecteur de l'écran d'ouverture : le shader n'est compilé qu'une fois, quel que soit le nombre de packs. */
@Composable
internal fun rememberPackSpotlight(): PackSpotlight = remember { SharedSpotlight }

/**
 * Projecteur venu d'en haut, en mode additif : un cône de [lamp] vers [target] (milieu de l'ouverture) qui descend
 * avec [rise] (0..1) et s'arrête à l'ouverture, d'intensité [strength], aux couleurs [uniforms] de la meilleure carte
 * (voir `spotlightUniforms`). [time] (en secondes) fait dériver rayons, brume, poussières et l'irisation du chrome.
 */
internal fun DrawScope.drawPackSpotlight(
    spotlight: PackSpotlight,
    uniforms: FloatArray,
    time: Float,
    strength: Float,
    rise: Float,
    lamp: Offset,
    target: Offset,
    halfWidth: Float,
) {
    if (strength <= 0f || rise <= 0f) return
    with(spotlight) { draw(uniforms, time, strength, rise, lamp, target, halfWidth) }
}
