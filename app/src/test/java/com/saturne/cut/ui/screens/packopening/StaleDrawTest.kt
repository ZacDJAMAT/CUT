package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StaleDrawTest {
    private val drawnFrom = PlayerGachaState(totalPacksOpened = 4)
    private val afterPurchase = drawnFrom.copy(totalPacksOpened = 5)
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

    @Test fun `sachet scelle avec son groupe en tirage il est retire aussi`() =
        assertTrue(withdraw(state = sealed.copy(preparingBundle = true)))

    @Test fun `carte suivante puis recapitulatif apres la derniere`() {
        val twoCards = pack.copy(cards = List(2) { CutCardModel(id = "$it", name = "#$it", kind = CardKind.MOVIE, rarity = CardRarity.RARE) })
        val reveal = PackOpeningUiState(phase = PackPhase.CARD_REVEAL, revealPack = twoCards)
        assertEquals(1, reveal.nextCardOrSummary().currentCardIndex)
        assertEquals(PackPhase.SUMMARY, reveal.copy(currentCardIndex = 1).nextCardOrSummary().phase)
        assertTrue(reveal.skippedToSummary().isAutoSkipping)
        assertEquals(PackPhase.SUMMARY, reveal.copy(phase = PackPhase.SEALED_PACK).skippedToSummary().phase)
    }

    @Test fun `un autre sachet a pris la place entre-temps`() {
        val other = pack.copy(isGodPack = true)
        assertFalse(withdraw(state = sealed.copy(currentPack = other)))
    }

    @Test fun `pack paye montre scelle avec son solde de depart et ses badges`() {
        val drawn = DrawnPack(pack, drawnFrom, PackOwnership(setOf("1"), mapOf("2" to 50)), billetsBefore = 320)
        val shown = PackOpeningUiState().withPurchasedPack(drawn)
        assertEquals(PackPhase.SEALED_PACK, shown.phase)
        assertTrue(shown.currentPack === pack)
        assertTrue(shown.revealPack === pack)
        assertEquals(1, shown.bundleSize)
        assertEquals(320, shown.billetsBeforePack)
        assertEquals(setOf("1"), shown.newCardIdsInCurrentPack)
        assertEquals(mapOf("2" to 50), shown.duplicateRewards)
        assertNull(shown.starterPackNumber)
    }

    @Test fun `lot paye de plusieurs packs la pile et les cartes fusionnees sans demande d'approche`() {
        val merged = pack.copy(isGodPack = true)
        val drawn = DrawnPack(
            pack, drawnFrom, PackOwnership(setOf("7"), mapOf("8" to 20)), billetsBefore = 100,
            revealPack = merged, packCount = 3, tier = PackTier.RUBY,
        )
        val before = PackOpeningUiState(bundleRequest = 0)
        val shown = before.withPurchasedPack(drawn)
        assertEquals(PackPhase.SEALED_PACK, shown.phase)
        assertTrue(shown.currentPack === pack)
        assertTrue(shown.revealPack === merged)
        assertEquals(3, shown.bundleSize)
        assertEquals(3, shown.purchasedCount)
        assertEquals(PackTier.RUBY, shown.packTier)
        assertEquals(before.bundleRequest, shown.bundleRequest)
        assertEquals(setOf("7"), shown.newCardIdsInCurrentPack)
        assertEquals(mapOf("8" to 20), shown.duplicateRewards)
        assertEquals(100, shown.billetsBeforePack)
    }

    @Test fun `groupe prepare dans l'onglet Boosters avance le jeton d'approche`() {
        val merged = pack.copy(isGodPack = true)
        val shown = sealed.withBundle(PreparedBundle(4, merged, PackOwnership(emptySet(), emptyMap())))
        assertEquals(4, shown.bundleSize)
        assertTrue(shown.revealPack === merged)
        assertEquals(sealed.bundleRequest + 1, shown.bundleRequest)
        assertNull(shown.purchasedCount)
    }
}
