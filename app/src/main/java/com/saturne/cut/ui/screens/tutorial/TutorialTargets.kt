package com.saturne.cut.ui.screens.tutorial

import androidx.compose.runtime.Stable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.InspectorInfo
import com.saturne.cut.domain.tutorial.TutorialTarget

/**
 * Où sont, à l'écran, les éléments que la visite du tutoriel montre : rectangles en pixels, dans le repère de la racine de
 * l'app. Lu par le calque pour percer ses trous ; seuls les éléments affichés y figurent (un élément retiré s'efface).
 */
@Stable
class TutorialTargetRegistry {
    /**
     * Un état par cible : qui lit une cible n'est prévenu que de ses mouvements à elle (le glissement d'une autre, la
     * barre de navigation qui se pose... ne recomposent pas le calque).
     */
    private val rects: Map<TutorialTarget, MutableState<Rect?>> = TutorialTarget.entries.associateWith { mutableStateOf(null) }

    operator fun get(target: TutorialTarget): Rect? = rects.getValue(target).value

    fun update(target: TutorialTarget, bounds: Rect) {
        val slot = rects.getValue(target)
        // Même place : pas d'écriture, donc rien à redessiner
        if (slot.value != bounds) slot.value = bounds
    }

    /**
     * Retire la place [bounds] de [target], seulement si c'est encore elle : un élément qui part après qu'un autre a pris
     * la même cible (changement d'écran) n'efface pas la place du nouveau.
     */
    fun remove(target: TutorialTarget, bounds: Rect) {
        val slot = rects.getValue(target)
        if (slot.value == bounds) slot.value = null
    }
}

/** Registre des cibles ; null hors de l'app (aperçus) : [tutorialTarget] n'a alors aucun effet. */
val LocalTutorialTargets = staticCompositionLocalOf<TutorialTargetRegistry?> { null }

/**
 * Déclare cet élément comme cible [id] du tutoriel : sa place est tenue à jour dans [LocalTutorialTargets] et retirée quand
 * il quitte l'écran. Sans registre, rien ne se passe.
 */
fun Modifier.tutorialTarget(id: TutorialTarget): Modifier = this then TutorialTargetElement(id)

private data class TutorialTargetElement(val id: TutorialTarget) : ModifierNodeElement<TutorialTargetNode>() {
    override fun create() = TutorialTargetNode(id)

    override fun update(node: TutorialTargetNode) = node.retarget(id)

    override fun InspectorInfo.inspectableProperties() {
        name = "tutorialTarget"
        properties["id"] = id
    }
}

private class TutorialTargetNode(private var id: TutorialTarget) :
    Modifier.Node(), GlobalPositionAwareModifierNode, CompositionLocalConsumerModifierNode {
    /** Registre où la place a été publiée, et cette place : c'est elle, et elle seule, qu'il faut retirer au départ. */
    private var registry: TutorialTargetRegistry? = null
    private var published: Rect? = null

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        val current = currentValueOf(LocalTutorialTargets) ?: return
        val bounds = coordinates.boundsInRoot()
        registry = current
        published = bounds
        current.update(id, bounds)
    }

    override fun onDetach() = withdraw()

    fun retarget(next: TutorialTarget) {
        if (next == id) return
        withdraw()
        id = next
    }

    private fun withdraw() {
        published?.let { registry?.remove(id, it) }
        registry = null
        published = null
    }
}
