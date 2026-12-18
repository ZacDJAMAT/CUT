package com.saturne.cut.ui.screens.packopening.components.duplicate

import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuplicateSequenceTest {
    @Test
    fun `la repartition des billets garde la somme exacte`() {
        CardRarity.entries.forEach { rarity ->
            listOf(50, 100, 250, 500, 1000).forEach { total ->
                val parts = splitBillets(total, billCount(rarity))
                assertEquals(billCount(rarity), parts.size)
                assertEquals(total, parts.sum())
                assertTrue(parts.max() - parts.min() <= 1)
            }
        }
    }

    @Test
    fun `plus la carte est rare plus il y a de billets en vol`() {
        val counts = CardRarity.entries.sortedBy { it.ordinal }.map(::billCount)
        assertEquals(counts.sorted(), counts)
    }

    @Test
    fun `sans doublon la sequence est deja terminee et affiche le solde reel`() {
        val sequence = DuplicateSequence(emptyList(), baseBillets = 40)
        assertTrue(sequence.done)
        assertEquals(1234, sequence.shownBillets(current = 1234))
    }

    @Test
    fun `avant la fin le solde affiche part de celui d'avant le pack`() {
        val sequence = DuplicateSequence(listOf(DuplicateItem("a", CardRarity.RARE, 100)), baseBillets = 40)
        assertFalse(sequence.done)
        assertEquals(40, sequence.shownBillets(current = 140))
    }

    @Test
    fun `passer pose l'etat final d'un coup`() {
        val sequence = DuplicateSequence(
            listOf(DuplicateItem("a", CardRarity.RARE, 100), DuplicateItem("b", CardRarity.COMMON, 50)),
            baseBillets = 10,
        )
        sequence.finishNow()
        assertTrue(sequence.done)
        assertEquals(setOf("a", "b"), sequence.removed)
        assertEquals(160, sequence.shownBillets(current = 160))
    }
}
