package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.deck.DeckBuilder
import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.gacha.BoosterGachaEngine.Companion.CARDS_PER_PACK
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.tutorial.TutorialStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StarterPacksTest {

    private val slots = StarterPacks.PACKS.flatten()

    @Test
    fun `trois packs de la taille d'un pack ordinaire`() {
        assertEquals(3, StarterPacks.COUNT)
        assertTrue(StarterPacks.PACKS.all { it.size == CARDS_PER_PACK })
    }

    @Test
    fun `une seule legendaire et aucune mythique`() {
        assertEquals(1, slots.count { it.rarity == CardRarity.LEGENDARY })
        assertEquals(0, slots.count { it.rarity == CardRarity.MYTHIC })
    }

    @Test
    fun `chaque plafond de cout laisse des cartes possibles dans la rarete`() {
        assertTrue(slots.all { slot -> (slot.maxCost ?: Int.MAX_VALUE) >= StarterCatalog.costRange(slot.rarity).first })
    }

    @Test
    fun `la recette suffit a un premier deck meme avec les cartes les plus cheres`() {
        val worst = slots.mapIndexed { i, slot -> DeckCard(i, slot.kind.isPerson, StarterCatalog.worstCost(slot), isMythic = false) }
        assertTrue(DeckBuilder.canComplete(emptyList(), worst))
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
