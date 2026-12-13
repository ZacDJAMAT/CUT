package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.BoosterGachaEngine.Companion.CARDS_PER_PACK
import com.saturne.cut.domain.tutorial.TutorialStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterPacksTest {

    @Test
    fun `chaque pack a la taille d'un pack ordinaire`() {
        assertTrue(StarterPacks.PACKS.all { it.size == CARDS_PER_PACK })
    }

    @Test
    fun `aucune carte n'apparait deux fois`() {
        val ids = StarterPacks.PACKS.flatten()
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun `les packs sont dus au premier lancement seulement`() {
        assertTrue(StarterPacks.isDue(TutorialStage.NOT_STARTED, opened = 0))
        assertTrue(StarterPacks.isDue(TutorialStage.NOT_STARTED, opened = StarterPacks.COUNT - 1))
        assertFalse(StarterPacks.isDue(TutorialStage.NOT_STARTED, opened = StarterPacks.COUNT))
        assertFalse(StarterPacks.isDue(TutorialStage.MATCH_DONE, opened = 0))
        assertFalse(StarterPacks.isDue(TutorialStage.DONE, opened = 0))
    }
}
