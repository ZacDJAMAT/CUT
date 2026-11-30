package com.saturne.cut.ui.screens.packopening.components.sealed

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope

/**
 * Gestes du sachet : un appui (sans glisser) approche le sachet ou passe l'ouverture, un glissement le tourne
 * (en lévitation) ou le coupe le long de la ligne (approché). [bob] donne le décalage courant de la lévitation.
 */
internal suspend fun PointerInputScope.detectPackGestures(state: SealedPackState, geometry: PackGeometry, bob: () -> Float) {
    fun probe(point: Offset) = geometry.probe(point, state.focus.value, bob())

    awaitEachGesture {
        val down = awaitFirstDown()
        var dragging = false
        var last = down.position
        while (true) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
            if (change == null || !change.pressed) {
                when {
                    dragging -> state.onDragEnd()
                    // Relâchement déjà consommé (geste annulé ou capté ailleurs) : ce n'est pas un appui
                    change != null && !change.isConsumed ->
                        state.onTap(geometry.contains(change.position, state.focus.value, bob()))
                }
                break
            }
            if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                dragging = true
                state.onDragStart(probe(down.position))
            }
            if (dragging) {
                change.consume()
                state.onDrag(probe(change.position), change.position.x - last.x)
            }
            last = change.position
        }
    }
}
