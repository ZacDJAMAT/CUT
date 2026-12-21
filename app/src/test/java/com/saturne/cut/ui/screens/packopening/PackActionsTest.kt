package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.PackRefill
import com.saturne.cut.domain.gacha.model.PackStock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PackActionsTest {
    private val next = 1_000L

    private fun limited(available: Int) = PackStock.Limited(available, next.takeIf { available < PackRefill.MAX_STOCK })

    private fun actions(
        stock: PackStock,
        phase: PackPhase = PackPhase.SEALED_PACK,
        starter: Boolean = false,
        preparing: Boolean = false,
    ) = packActions(phase, stock, starter, preparing)

    @Test fun `zero pack bouton grise avec le prochain pack`() {
        val result = actions(limited(0), phase = PackPhase.RECHARGING)
        assertTrue(result.visible)
        assertFalse(result.enabled)
        assertEquals(next, result.countdownTargetMs)
    }

    @Test fun `un pack ouverture x1 chemin d'un pack seul`() {
        val result = actions(limited(1))
        assertTrue(result.enabled)
        assertEquals(1, result.openCount)
        assertFalse(result.isBundle)
        assertNull(result.countdownTargetMs)
    }

    @Test fun `de deux a cinq packs le bouton ouvre tout le stock en groupe`() {
        (2..5).forEach { count ->
            assertEquals(PackActions(true, true, count, null), actions(limited(count)))
            assertTrue(actions(limited(count)).isBundle)
        }
    }

    @Test fun `le groupe ne depasse jamais le maximum`() {
        assertEquals(PackRefill.MAX_STOCK, actions(PackStock.Limited(9, null)).openCount)
    }

    @Test fun `stock inconnu rien ne s'ouvre, sans compte a rebours`() {
        val result = actions(PackStock.Unknown, phase = PackPhase.RECHARGING)
        assertFalse(result.enabled)
        assertNull(result.countdownTargetMs)
    }

    @Test fun `pack de bienvenue un seul, sans compte a rebours`() {
        val result = actions(limited(0), starter = true)
        assertTrue(result.enabled)
        assertEquals(1, result.openCount)
        assertNull(result.countdownTargetMs)
        assertEquals(1, actions(limited(5), starter = true).openCount)
    }

    @Test fun `groupe en preparation tout attend`() {
        assertFalse(actions(limited(4), preparing = true).enabled)
    }

    @Test fun `bouton cache hors sachet et attente`() {
        listOf(PackPhase.LOADING_POOL, PackPhase.ERROR, PackPhase.CARD_REVEAL, PackPhase.SUMMARY).forEach { phase ->
            val result = actions(limited(0), phase = phase)
            assertFalse("phase $phase", result.visible)
            assertFalse("phase $phase", result.enabled)
            assertNull("phase $phase", result.countdownTargetMs)
        }
    }

    @Test fun `attente avec des packs revenus bouton grise sans compte a rebours le temps de preparer`() {
        val result = actions(limited(2), phase = PackPhase.RECHARGING)
        assertFalse(result.enabled)
        assertNull(result.countdownTargetMs)
    }

    @Test fun `mode boutique le bouton ouvre tout le lot paye, sans stock ni compte a rebours`() {
        (1..5).forEach { count ->
            val result = packActions(PackPhase.SEALED_PACK, PackStock.Unknown, starter = false, preparingBundle = false, purchasedCount = count)
            assertEquals(PackActions(true, true, count, null), result)
        }
    }

    @Test fun `mode boutique ignore le stock gratuit et son compte a rebours`() {
        val result = packActions(PackPhase.SEALED_PACK, limited(0), starter = false, preparingBundle = false, purchasedCount = 3)
        assertEquals(3, result.openCount)
        assertNull(result.countdownTargetMs)
    }
}
