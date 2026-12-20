package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PackBundle
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PackBundleTest {

    private fun card(id: Int, rarity: CardRarity) = CutCardModel(id = id.toString(), name = "#$id", kind = CardKind.MOVIE, rarity = rarity)

    private fun pack(vararg cards: Pair<Int, CardRarity>, opened: Int, godPack: Boolean = false): BoosterPackResult {
        val list = cards.map { (id, rarity) -> card(id, rarity) }
        return BoosterPackResult(list, list.maxOf { it.rarity }, godPack, PlayerGachaState(totalPacksOpened = opened))
    }

    private val a = pack(1 to CardRarity.COMMON, 2 to CardRarity.RARE, 3 to CardRarity.MYTHIC, opened = 1)
    private val b = pack(4 to CardRarity.COMMON, 5 to CardRarity.EPIC, opened = 2)
    private val c = pack(6 to CardRarity.RARE, 7 to CardRarity.LEGENDARY, opened = 3)

    @Test fun `lumiere de la meilleure carte de tous les packs`() {
        assertEquals(CardRarity.MYTHIC, PackBundle(listOf(b, a, c)).glowRarity)
        assertEquals(CardRarity.LEGENDARY, PackBundle(listOf(b, c)).glowRarity)
    }

    @Test fun `cartes par rarete croissante, ordre des packs garde a rarete egale`() {
        val ids = PackBundle(listOf(a, b, c)).cards.map { it.id }
        assertEquals(listOf("1", "4", "2", "6", "5", "7", "3"), ids)
    }

    @Test fun `etat final celui du dernier pack`() {
        assertEquals(3, PackBundle(listOf(a, b, c)).finalState.totalPacksOpened)
    }

    @Test fun `pack de revelation fusionne`() {
        val reveal = PackBundle(listOf(a, b, c)).asRevealPack()
        assertEquals(7, reveal.cards.size)
        assertEquals(CardRarity.MYTHIC, reveal.packGlowRarity)
        assertEquals(c.updatedState, reveal.updatedState)
        assertFalse(reveal.isGodPack)
    }

    @Test fun `god pack seulement si tous le sont`() {
        val god1 = pack(1 to CardRarity.EPIC, opened = 1, godPack = true)
        val god2 = pack(2 to CardRarity.MYTHIC, opened = 2, godPack = true)
        assertTrue(PackBundle(listOf(god1, god2)).asRevealPack().isGodPack)
        assertFalse(PackBundle(listOf(god1, b)).asRevealPack().isGodPack)
    }

    @Test fun `un seul pack est rendu tel quel`() {
        assertSame(a, PackBundle(listOf(a)).asRevealPack())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `groupe vide refuse`() {
        PackBundle(emptyList())
    }
}
