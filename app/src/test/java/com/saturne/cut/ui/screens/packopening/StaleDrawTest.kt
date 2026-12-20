package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleDrawTest {
    private val drawnFrom = PlayerGachaState(totalPacksOpened = 4, packsSinceLastRare = 0, packsSinceLastEpic = 4)
    private val afterPurchase = drawnFrom.copy(totalPacksOpened = 5, packsSinceLastEpic = 5)
    private val pack = BoosterPackResult(emptyList(), CardRarity.RARE, isGodPack = false, updatedState = afterPurchase)
    private val sealed = PackOpeningUiState(phase = PackPhase.SEALED_PACK, currentPack = pack)

    private fun withdraw(
        state: PackOpeningUiState = sealed,
        persisted: BoosterPackResult? = null,
        from: PlayerGachaState? = drawnFrom,
        pity: PlayerGachaState = afterPurchase,
    ) = shouldWithdrawStaleDraw(state, pack, persisted, from, pity)

    @Test fun `sachet scelle tire avant un achat il est retire`() = assertTrue(withdraw())

    @Test fun `pity inchangee le sachet reste`() = assertFalse(withdraw(pity = drawnFrom))

    @Test fun `sachet deja coupe il va a son terme`() = assertFalse(withdraw(persisted = pack))

    @Test fun `pack de bienvenue jamais retire`() {
        assertFalse(withdraw(state = sealed.copy(starterPackNumber = 1), from = null))
        assertFalse(withdraw(state = sealed.copy(starterPackNumber = 1)))
    }

    @Test fun `hors sachet scelle rien n'est retire`() {
        listOf(PackPhase.CARD_REVEAL, PackPhase.SUMMARY, PackPhase.RECHARGING, PackPhase.LOADING_POOL).forEach { phase ->
            assertFalse(phase.name, withdraw(state = sealed.copy(phase = phase)))
        }
    }

    @Test fun `un autre sachet a pris la place entre-temps`() {
        val other = pack.copy(isGodPack = true)
        assertFalse(withdraw(state = sealed.copy(currentPack = other)))
    }

    @Test fun `retrait le sachet disparait et l'ecran attend le suivant`() {
        val withdrawn = sealed.withdrawnForRedraw()
        assertEquals(PackPhase.LOADING_POOL, withdrawn.phase)
        assertNull(withdrawn.currentPack)
    }

    @Test fun `pack paye montre scelle avec son solde de depart et ses badges`() {
        val drawn = DrawnPack(pack, drawnFrom, PackOwnership(setOf("1"), mapOf("2" to 50)), billetsBefore = 320)
        val shown = PackOpeningUiState().withPurchasedPack(drawn)
        assertEquals(PackPhase.SEALED_PACK, shown.phase)
        assertTrue(shown.currentPack === pack)
        assertEquals(320, shown.billetsBeforePack)
        assertEquals(setOf("1"), shown.newCardIdsInCurrentPack)
        assertEquals(mapOf("2" to 50), shown.duplicateRewards)
        assertNull(shown.starterPackNumber)
    }
}
