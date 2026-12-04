package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * Repli de l'en-tête de la collection : il se replie quand on descend dans les cartes et réapparaît dès qu'on remonte,
 * pour laisser plus de place aux cartes. [connection] se branche au-dessus de la grille, dans le défilement imbriqué.
 */
@Stable
internal class CollapsingHeaderState {
    private var heightPx by mutableIntStateOf(0)

    /** Décalage vers le haut, de -hauteur (replié) à 0 (déployé). */
    var offsetPx by mutableFloatStateOf(0f)
        private set

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset(0f, consume(available.y))
    }

    /** Hauteur mesurée de l'en-tête déployé : borne du repli, que le décalage en cours ne dépasse jamais. */
    fun onMeasured(height: Int) {
        heightPx = height
        offsetPx = offsetPx.coerceAtLeast(-height.toFloat())
    }

    /** Redéploie l'en-tête (changement de mode, rien à faire défiler, recherche qui prend le focus). */
    fun expand() { offsetPx = 0f }

    private fun consume(deltaY: Float): Float {
        val newOffset = (offsetPx + deltaY).coerceIn(-heightPx.toFloat(), 0f)
        val consumed = newOffset - offsetPx
        offsetPx = newOffset
        return consumed
    }
}

@Composable
internal fun rememberCollapsingHeaderState(): CollapsingHeaderState = remember { CollapsingHeaderState() }

/** L'en-tête ne consomme rien lui-même : il ne fait que relayer son glissé aux parents. */
private val RelayOnly = object : NestedScrollConnection {}

/**
 * Conteneur de l'en-tête repliable : décalé de [CollapsingHeaderState.offsetPx] et rogné, jamais plus haut que la place offerte.
 * Glisser l'en-tête verticalement le replie ou le déplie, avec la barre du haut : utile quand la grille n'a presque plus de place
 * (paysage, clavier ouvert). Le glissé passe par le défilement imbriqué, comme celui de la grille, pour suivre le même ordre de repli.
 * @param dragEnabled faux sans cartes à faire défiler : un repli au glissé n'aurait alors plus aucun geste pour revenir
 */
@Composable
internal fun CollapsibleHeader(
    state: CollapsingHeaderState,
    dragEnabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val dispatcher = remember { NestedScrollDispatcher() }
    val dragState = rememberDraggableState { delta ->
        dispatcher.dispatchPreScroll(Offset(0f, delta), NestedScrollSource.UserInput)
    }
    Box(
        modifier
            // Le geste est capté avant le décalage : la zone tactile ne glisse pas sous le doigt pendant le repli
            .nestedScroll(RelayOnly, dispatcher)
            .draggable(dragState, Orientation.Vertical, enabled = dragEnabled)
            .clipToBounds()
            .layout { measurable, constraints ->
                // Mesuré sans borne de hauteur : en paysage ou en grande police, l'en-tête garde sa vraie hauteur (rapportée
                // à l'état) au lieu d'être écrasé ; la partie qui dépasse devient accessible en le repliant en partie.
                // Quand il tient dans la place offerte (cas courant), rien ne change.
                val placeable = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
                val offset = state.offsetPx.roundToInt()
                layout(placeable.width, (placeable.height + offset).coerceIn(0, constraints.maxHeight)) {
                    placeable.placeRelative(0, offset)
                }
            }
    ) {
        Box(Modifier.onSizeChanged { state.onMeasured(it.height) }) { content() }
    }
}
