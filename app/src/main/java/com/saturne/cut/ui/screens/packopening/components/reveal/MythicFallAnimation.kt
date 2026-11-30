package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.LegendaryVibration
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.MYTHIC_BURN_MS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Chute de la carte mythique, puis durée de la vidéo de verre cassé (3,1 s) dont les 400 dernières ms sont un fondu. */
private const val MYTHIC_FALL_MS = 420
private const val MYTHIC_SHATTER_MS = 3100L
private const val MYTHIC_SHATTER_FADE_MS = 400

/** Tremblement de tout l'écran à l'impact de la carte mythique. */
private const val MYTHIC_SHAKE_MS = 1100

/** Fondu de sortie du titre et de la description du mythe, quand la carte va tomber. */
private const val MYTHIC_CRAWL_FADE_MS = 400

/**
 * Temps de lecture ajouté après la fin du feu, avant la chute de la carte : le texte continue de défiler lentement sur le fond noir.
 * Il dépend de la longueur de la description (63 à 145 caractères dans la base), borné entre le minimum et le maximum.
 */
private const val MYTHIC_READ_BASE_MS = 1200
private const val MYTHIC_READ_PER_CHAR_MS = 18
private const val MYTHIC_READ_MIN_MS = 1500
private const val MYTHIC_READ_MAX_MS = 4000

/** Saut de la pellicule : montée de l'écran noir autour de la carte encore opaque. */
private const val MYTHIC_SKIP_BLACK_IN_MS = 250

/** Saut de la pellicule : disparition de la carte une fois l'écran noir total, sans rien de visible dessous. */
private const val MYTHIC_SKIP_CARD_OUT_MS = 300

/** Saut de la pellicule : le noir reste installé un instant avant la chute, comme après la brûlure. */
private const val MYTHIC_SKIP_HOLD_MS = 200L

/** Durée de l'embrasement de la carte mythique à l'atterrissage (flash et éclairs). */
internal const val MYTHIC_SURGE_MS = 1900

/**
 * Fin de la révélation d'une carte mythique : la pellicule brûle sur un écran noir pendant que le mythe défile, la carte
 * disparaît puis tombe du haut de l'écran ; à l'impact tout l'écran tremble, le verre éclate et la carte s'embrase.
 */
@Stable
internal class MythicFallAnimation(private val scope: CoroutineScope) {
    /** Avancée du feu sur la pellicule (0..1). */
    val burnProgress = Animatable(0f)

    /**
     * Titre et description du mythe, qui défilent derrière la pellicule pendant qu'elle brûle. Invisible (0) tant que la
     * brûlure n'a pas démarré : si on saute la pellicule, elle n'a jamais lieu et le texte ne doit pas apparaître.
     */
    val crawlAlpha = Animatable(0f)

    /** Avancement du texte (0..1) : il dure la combustion plus le temps de lecture, donc plus que [burnProgress]. */
    val crawlProgress = Animatable(0f)

    /**
     * Opacité de la carte actuelle et de sa pellicule : 0 entre la sortie de la pellicule et la chute. Animée (et non un
     * booléen) pour que le saut puisse effacer la carte en fondu au lieu de la faire disparaître d'une image à l'autre.
     */
    val cardAlpha = Animatable(1f)

    /** Chute de la carte : 0 = au-dessus de l'écran, 1 = en place. */
    val fall = Animatable(1f)

    /** Tremblement de l'écran à l'impact, de 1 à 0. */
    val shake = Animatable(0f)

    var shatterPlaying by mutableStateOf(false)
    val shatterAlpha = Animatable(1f)

    /**
     * Écran noir derrière la carte actuelle (brûlure de la pellicule, ou fondu d'un saut) et jusqu'à la chute de la carte :
     * il cache tout le reste de l'écran.
     */
    var blackout by mutableStateOf(false)

    /** Opacité de l'écran noir : 1 d'emblée (déroulé normal), sauf au saut où il monte depuis 0 ; redescend à l'éclat du verre. */
    val blackoutAlpha = Animatable(1f)

    /** Décharge rubis (flash, éclairs rouges, lueur) : active dès que la carte tombe, puis permanente tant qu'elle est affichée. */
    var aura by mutableStateOf(false)

    /** Avancement de l'embrasement à l'atterrissage : 0 avant l'impact, 1 une fois terminé (éclairs et lueur continuent). */
    val surgeProgress = Animatable(0f)

    /** La pellicule est consumée : la carte disparaît le temps du dézoom, le mythe s'efface. */
    suspend fun hideCard() {
        cardAlpha.snapTo(0f)
        blackout = true
        scope.launch { crawlAlpha.animateTo(0f, tween(MYTHIC_CRAWL_FADE_MS, easing = LinearEasing)) }
    }

    /**
     * Saut de la pellicule : l'écran noir monte autour de la carte encore opaque, puis la carte et sa pellicule s'effacent
     * sur le noir total, qui tient un instant avant la chute. Les deux fondus s'enchaînent (ils ne se superposent pas) :
     * à chaque instant, soit le noir, soit la carte est opaque, et la pile ou le décor doré dessous ne transparaissent jamais.
     */
    suspend fun veilSkippedFilm() {
        // Le noir repart de transparent AVANT d'être affiché : dans l'ordre inverse, une image noire opaque passerait
        blackoutAlpha.snapTo(0f)
        blackout = true
        blackoutAlpha.animateTo(1f, tween(MYTHIC_SKIP_BLACK_IN_MS, easing = LinearEasing))
        cardAlpha.animateTo(0f, tween(MYTHIC_SKIP_CARD_OUT_MS, easing = LinearEasing))
        delay(MYTHIC_SKIP_HOLD_MS)
    }

    /** La pellicule brûle pendant que le mythe défile, puis on laisse le temps de finir de le lire. */
    suspend fun burn(description: String?, haptics: RevealHaptics) {
        blackout = true
        // Le texte devient visible maintenant (et seulement maintenant) : si on a sauté la brûlure, il n'aura jamais été affiché
        crawlAlpha.snapTo(1f)
        // Crépitement du feu pendant toute la combustion
        haptics.play(LegendaryVibration.BURN)
        val readMs = readingTimeMs(description)
        scope.launch { crawlProgress.animateTo(1f, tween(MYTHIC_BURN_MS + readMs, easing = LinearEasing)) }
        burnProgress.animateTo(1f, tween(MYTHIC_BURN_MS, easing = LinearEasing))
        delay(readMs.toLong())
    }

    /** La carte tombe sur le fond noir ; à l'impact, tout l'écran tremble, coup sec et verre qui éclate. */
    suspend fun fall(haptics: RevealHaptics) {
        fall.snapTo(0f)
        cardAlpha.snapTo(1f)
        aura = true
        fall.animateTo(1f, tween(MYTHIC_FALL_MS, easing = FastOutLinearInEasing))
        haptics.play(LegendaryVibration.IMPACT)
        shatterPlaying = true
        scope.launch { surgeProgress.animateTo(1f, tween(MYTHIC_SURGE_MS, easing = LinearEasing)) }
        scope.launch {
            shake.snapTo(1f)
            shake.animateTo(0f, tween(MYTHIC_SHAKE_MS, easing = LinearEasing))
        }
        delay(MYTHIC_SHATTER_MS - MYTHIC_SHATTER_FADE_MS)
        fadeOutShatter()
    }

    /** Le fond noir et le verre s'effacent ensemble, la carte reste. */
    private suspend fun fadeOutShatter() {
        scope.launch { blackoutAlpha.animateTo(0f, tween(MYTHIC_SHATTER_FADE_MS, easing = LinearEasing)) }
        shatterAlpha.animateTo(0f, tween(MYTHIC_SHATTER_FADE_MS, easing = LinearEasing))
        shatterPlaying = false
        blackout = false
    }

    private fun readingTimeMs(description: String?): Int =
        (MYTHIC_READ_BASE_MS + MYTHIC_READ_PER_CHAR_MS * (description?.length ?: 0))
            .coerceIn(MYTHIC_READ_MIN_MS, MYTHIC_READ_MAX_MS)
}
