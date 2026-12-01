package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.screens.packopening.components.reveal.CrossfadePlan
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundStyle
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundStyle.COMMON
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundStyle.EPIC
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundStyle.RARE
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundTarget.HiddenCard
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundTarget.None
import com.saturne.cut.ui.screens.packopening.components.reveal.RevealBackgroundTarget.Shown
import com.saturne.cut.ui.screens.packopening.components.reveal.backgroundRarity
import com.saturne.cut.ui.screens.packopening.components.reveal.planCrossfade
import com.saturne.cut.ui.screens.packopening.components.reveal.revealBackgroundTarget
import com.saturne.cut.ui.screens.packopening.components.reveal.style
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RevealBackgroundTest {

    private val initialOrder = listOf(COMMON, RARE, EPIC)

    private val pack = listOf(CardRarity.COMMON, CardRarity.RARE, CardRarity.LEGENDARY, CardRarity.EPIC, CardRarity.MYTHIC)

    @Test
    fun visibleRaritiesGetTheirOwnBackground() {
        assertEquals(Shown(COMMON), revealBackgroundTarget(CardRarity.COMMON, autoSkipping = false))
        assertEquals(Shown(RARE), revealBackgroundTarget(CardRarity.RARE, autoSkipping = false))
        assertEquals(Shown(EPIC), revealBackgroundTarget(CardRarity.EPIC, autoSkipping = false))
    }

    @Test
    fun hiddenRaritiesShareTheSameQuickExit() {
        assertEquals(HiddenCard, revealBackgroundTarget(CardRarity.LEGENDARY, autoSkipping = false))
        assertEquals(HiddenCard, revealBackgroundTarget(CardRarity.MYTHIC, autoSkipping = false))
        assertNull(HiddenCard.style)
    }

    @Test
    fun autoSkipRemovesTheBackgroundWithANormalExitWhateverTheCard() {
        CardRarity.entries.forEach { assertEquals(None, revealBackgroundTarget(it, autoSkipping = true)) }
        assertEquals(None, revealBackgroundTarget(null, autoSkipping = true))
    }

    @Test
    fun noCardMeansNoBackgroundWithANormalExit() {
        assertEquals(None, revealBackgroundTarget(null, autoSkipping = false))
        assertNull(None.style)
    }

    @Test
    fun topCardGivesTheColourOutsideAnEjection() {
        assertEquals(CardRarity.RARE, backgroundRarity(pack, currentIndex = 1, isEjecting = false))
    }

    @Test
    fun ejectionTowardsAHiddenCardAnnouncesTheQuickExit() {
        val rarity = backgroundRarity(pack, currentIndex = 1, isEjecting = true)
        assertEquals(CardRarity.LEGENDARY, rarity)
        assertEquals(HiddenCard, revealBackgroundTarget(rarity, autoSkipping = false))
        assertEquals(HiddenCard, revealBackgroundTarget(backgroundRarity(pack, 3, isEjecting = true), autoSkipping = false))
    }

    @Test
    fun ejectingTheLastCardEndsTheBackground() {
        val rarity = backgroundRarity(pack, currentIndex = pack.lastIndex, isEjecting = true)
        assertNull(rarity)
        assertEquals(None, revealBackgroundTarget(rarity, autoSkipping = false))
    }

    @Test
    fun invisibleTargetRisesOnTopOfFrozenLayers() {
        val alphas = mapOf(COMMON to 1f, RARE to 0.4f, EPIC to 0f)
        val plan = planCrossfade(initialOrder, alphas::getValue, EPIC)
        assertEquals(CrossfadePlan(listOf(COMMON, RARE, EPIC), EPIC, emptyList(), listOf(COMMON, RARE)), plan)
    }

    @Test
    fun invisibleTargetBelowIsMovedOnTop() {
        val alphas = mapOf(COMMON to 0f, RARE to 1f, EPIC to 0f)
        val plan = planCrossfade(initialOrder, alphas::getValue, COMMON)
        assertEquals(listOf(RARE, EPIC, COMMON), plan.order)
        assertEquals(emptyList<RevealBackgroundStyle>(), plan.fadingOut)
        assertEquals(listOf(RARE, EPIC), plan.clearedAfter)
    }

    @Test
    fun partlyVisibleTargetKeepsItsPlaceWhileLayersAboveFadeOut() {
        // Retour vers la commune pendant qu'une rare montait par-dessus : la commune ne doit pas repasser devant d'un coup
        val alphas = mapOf(COMMON to 1f, RARE to 0.5f, EPIC to 0f)
        val plan = planCrossfade(initialOrder, alphas::getValue, COMMON)
        assertEquals(CrossfadePlan(initialOrder, COMMON, listOf(RARE, EPIC), emptyList()), plan)
    }

    @Test
    fun visibleTopTargetOnlyClearsWhatIsBelow() {
        val alphas = mapOf(COMMON to 1f, RARE to 1f, EPIC to 0.7f)
        val plan = planCrossfade(initialOrder, alphas::getValue, EPIC)
        assertEquals(CrossfadePlan(initialOrder, EPIC, emptyList(), listOf(COMMON, RARE)), plan)
    }

    @Test
    fun noTargetFadesEverythingOut() {
        val alphas = mapOf(COMMON to 0.3f, RARE to 1f, EPIC to 0f)
        val plan = planCrossfade(initialOrder, alphas::getValue, null)
        assertEquals(CrossfadePlan(initialOrder, null, initialOrder, emptyList()), plan)
    }
}
