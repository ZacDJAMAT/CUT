package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.saturne.cut.ui.screens.packopening.components.animations.SymbolLayers
import com.saturne.cut.ui.theme.toPalette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Apparition du fond depuis un écran sans fond (sortie du sachet, carte visible après une cachée). Plus longue que
 * l'extinction du projecteur du sachet (`OpeningTimeline.SPOT_FADE_END_MS - SPOT_FADE_START_MS`, la durée de
 * `BODY_DROP_MS`), lancée au même moment : le motif prend le relais de la lumière au lieu de surgir sous elle.
 */
private const val FADE_IN_MS = 600

/** Passage d'une couleur à l'autre entre deux cartes, lancé avec l'éjection de la carte du dessus. */
private const val CROSSFADE_MS = 500

/** Disparition du fond (saut automatique, récapitulatif). */
private const val FADE_OUT_MS = 450

/**
 * Disparition devant une légendaire ou une mythique, lancée avec l'éjection de la carte précédente : terminée bien avant
 * la fin de l'attente qui précède sa séquence (`CARD_HOLD_MS`, 500 ms), qui démarre ainsi sur l'écran d'origine.
 */
private const val HIDDEN_CARD_FADE_OUT_MS = 200

/**
 * Fondu enchaîné à jouer pour atteindre [fadingIn] (ou plus aucun fond).
 *
 * @property order ordre de dessin, du dessous au dessus.
 * @property fadingOut couches qui s'effacent pendant le fondu.
 * @property clearedAfter couches remises à zéro une fois le fondu terminé : cachées sous la cible devenue opaque, leur
 * disparition est invisible.
 */
internal data class CrossfadePlan(
    val order: List<RevealBackgroundStyle>,
    val fadingIn: RevealBackgroundStyle?,
    val fadingOut: List<RevealBackgroundStyle>,
    val clearedAfter: List<RevealBackgroundStyle>,
)

/**
 * Planifie le fondu vers [target] depuis l'état visible ([order], [alphaOf]) sans aucun saut d'image, même si un fondu
 * précédent a été interrompu :
 * - cible invisible : elle passe au-dessus (sans effet à l'écran puisque transparente) et monte par-dessus le reste, figé ;
 * - cible déjà en partie visible : la remettre au-dessus la ferait apparaître d'un coup ; elle monte donc à sa place
 *   pendant que les couches au-dessus d'elle s'effacent ;
 * - aucune cible : tout s'efface.
 */
internal fun planCrossfade(
    order: List<RevealBackgroundStyle>,
    alphaOf: (RevealBackgroundStyle) -> Float,
    target: RevealBackgroundStyle?,
): CrossfadePlan {
    if (target == null) return CrossfadePlan(order, fadingIn = null, fadingOut = order, clearedAfter = emptyList())
    if (alphaOf(target) <= 0f) {
        val below = order - target
        return CrossfadePlan(below + target, fadingIn = target, fadingOut = emptyList(), clearedAfter = below)
    }
    val index = order.indexOf(target)
    return CrossfadePlan(
        order = order,
        fadingIn = target,
        fadingOut = order.subList(index + 1, order.size).toList(),
        clearedAfter = order.subList(0, index).toList(),
    )
}

/**
 * Porteur du fond à symboles plein écran de la révélation, créé par [rememberRevealBackground] au niveau de l'écran pour
 * survivre au passage au récapitulatif (le temps de s'effacer). Une couche par couleur, chacune avec son opacité ; le
 * dessin n'en voit que la lecture ([SymbolLayers]), lue au dessin pour qu'aucun fondu ne recompose.
 *
 * Trois sorties : fondu enchaîné d'une couleur à l'autre, disparition devant une légendaire ou une mythique (courte, pour
 * que sa séquence démarre sur l'écran d'origine), et disparition plus douce pour le saut automatique et le récapitulatif.
 */
@Stable
internal class RevealBackgroundState : SymbolLayers {
    private val alphas = RevealBackgroundStyle.entries.associateWith { Animatable(0f) }

    /** Ordre de dessin des couches, du dessous au dessus. */
    var drawOrder: List<RevealBackgroundStyle> by mutableStateOf(RevealBackgroundStyle.entries.toList())
        private set

    fun alpha(style: RevealBackgroundStyle): Float = alphas.getValue(style).value

    /** Couleur principale de chaque rareté, dans l'ordre de [RevealBackgroundStyle]. */
    override val colors: List<Color> = RevealBackgroundStyle.entries.map { it.rarity.toPalette().background }

    override val layerCount: Int get() = drawOrder.size

    override fun layerColorIndex(position: Int): Int = drawOrder[position].ordinal

    override fun layerAlpha(position: Int): Float = alpha(drawOrder[position])

    /** Part de l'écran couverte par l'ensemble des couches (0..1) ; 0 : aucun fond, l'écran reste celui d'origine. */
    override val coverage: Float
        get() {
            // Boucle indexée : lu à chaque image, sans allouer d'itérateur
            var uncovered = 1f
            for (i in drawOrder.indices) uncovered *= 1f - alpha(drawOrder[i])
            return 1f - uncovered
        }

    /**
     * Indice dans [drawOrder] de la première couche à dessiner : une couche opaque cache tout ce qui est dessous. Hors
     * fondu, une seule image est donc dessinée ; pendant un fondu, deux (trois au plus si un fondu en interrompt un autre).
     */
    override fun lowestVisibleLayer(): Int {
        for (i in drawOrder.lastIndex downTo 0) if (alpha(drawOrder[i]) >= 1f) return i
        return 0
    }

    /**
     * Fondu enchaîné vers [target]. Interruptible : un nouvel appel annulant celui-ci repart des
     * opacités atteintes, sans saut.
     */
    suspend fun show(target: RevealBackgroundTarget) {
        val wasBlank = coverage <= 0f
        val plan = planCrossfade(drawOrder, ::alpha, target.style)
        drawOrder = plan.order
        // Apparition et disparition franches adoucies aux deux bouts. Un fondu enchaîné reste linéaire : interrompu par
        // l'éjection suivante, la nouvelle couche monte aussitôt au rythme où la précédente montait, sans temps mort.
        val (durationMs, easing) = when (target) {
            RevealBackgroundTarget.HiddenCard -> HIDDEN_CARD_FADE_OUT_MS to FastOutSlowInEasing
            RevealBackgroundTarget.None -> FADE_OUT_MS to FastOutSlowInEasing
            is RevealBackgroundTarget.Shown -> if (wasBlank) FADE_IN_MS to FastOutSlowInEasing else CROSSFADE_MS to LinearEasing
        }
        coroutineScope {
            plan.fadingOut.forEach { launch { fade(it, 0f, durationMs, easing) } }
            plan.fadingIn?.let { launch { fade(it, 1f, durationMs, easing) } }
        }
        plan.clearedAfter.forEach { alphas.getValue(it).snapTo(0f) }
    }

    /**
     * Un fondu repris à mi-course ne dure que la part du chemin qui reste. La courbe est portée par l'animation et non
     * appliquée au dessin : l'opacité affichée reste ainsi continue quand un fondu en interrompt un autre de courbe différente.
     */
    private suspend fun fade(style: RevealBackgroundStyle, target: Float, fullDurationMs: Int, easing: Easing) {
        val alpha = alphas.getValue(style)
        val durationMs = (fullDurationMs * abs(target - alpha.value)).roundToInt()
        alpha.animateTo(target, tween(durationMs, easing = easing))
    }
}
