package com.saturne.cut.ui.screens.tutorial

import androidx.compose.ui.geometry.Rect
import com.saturne.cut.domain.tutorial.TutorialTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TutorialTargetRegistryTest {
    @Test fun miseAJour_puisRetrait() {
        val registry = TutorialTargetRegistry()
        assertNull(registry[TutorialTarget.DECK_AUTO])
        registry.update(TutorialTarget.DECK_AUTO, Rect(1f, 2f, 3f, 4f))
        registry.update(TutorialTarget.DECK_AUTO, Rect(5f, 6f, 7f, 8f))
        assertEquals(Rect(5f, 6f, 7f, 8f), registry[TutorialTarget.DECK_AUTO])
        assertNull(registry[TutorialTarget.DECK_SLOTS])
        registry.remove(TutorialTarget.DECK_AUTO, Rect(5f, 6f, 7f, 8f))
        assertNull(registry[TutorialTarget.DECK_AUTO])
    }

    /** L'ancien élément part après que le nouveau a publié sa place : la place du nouveau reste. */
    @Test fun retraitDUnePlaceRemplacee_neLEffacePas() {
        val registry = TutorialTargetRegistry()
        val old = Rect(0f, 0f, 10f, 10f)
        val new = Rect(0f, 20f, 10f, 30f)
        registry.update(TutorialTarget.CINECLAP_DECK_TAB, old)
        registry.update(TutorialTarget.CINECLAP_DECK_TAB, new)
        registry.remove(TutorialTarget.CINECLAP_DECK_TAB, old)
        assertEquals(new, registry[TutorialTarget.CINECLAP_DECK_TAB])
    }
}
