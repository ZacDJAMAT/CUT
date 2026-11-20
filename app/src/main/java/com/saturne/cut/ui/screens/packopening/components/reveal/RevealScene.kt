package com.saturne.cut.ui.screens.packopening.components.reveal

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.screens.packopening.components.animations.legendary.ReelWidth

/** Dimensions de l'écran utiles à la révélation (le plein écran de la pellicule et de l'écran noir mythique). */
internal class RevealMetrics(val widthPx: Float, val widthDp: Float, val heightDp: Float) {
    /** Zoom pour que la bobine remplisse la largeur de l'écran. */
    val reelZoom = widthDp / ReelWidth.value

    /** Hauteur de pellicule qui, une fois zoomée, dépasse l'écran en haut et en bas. */
    val reelExtendedHeight = (heightDp / reelZoom * 1.4f).dp
}

@Composable
internal fun currentRevealMetrics(): RevealMetrics {
    val displayMetrics = LocalContext.current.resources.displayMetrics
    return RevealMetrics(
        widthPx = displayMetrics.widthPixels.toFloat(),
        widthDp = displayMetrics.widthPixels / displayMetrics.density,
        heightDp = displayMetrics.heightPixels / displayMetrics.density,
    )
}

/** Ce que partagent toutes les cartes de la pile pendant la révélation de la carte du dessus. */
@Stable
internal class RevealScene(
    val currentIndex: Int,
    val controller: CardRevealController,
    val tilt: StackTilt,
    val metrics: RevealMetrics,
    /** Temps (s) de l'aura mythique. */
    val auraTime: State<Float>,
)
