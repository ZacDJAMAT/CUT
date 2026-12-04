package com.saturne.cut.ui.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Calque qui avale tous les gestes du parent : rien en dessous ne réagit (appui, défilement, glissement).
 * À poser en dernier enfant de la `Box` pour qu'il soit au-dessus de tout le reste. Ne bloque que les gestes :
 * les actions passées par la sémantique (TalkBack) doivent être neutralisées par l'appelant.
 */
@Composable
fun BoxScope.TouchBlocker() {
    Spacer(
        Modifier
            .matchParentSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            }
    )
}
