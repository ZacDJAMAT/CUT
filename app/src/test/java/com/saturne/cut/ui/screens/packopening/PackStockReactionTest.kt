package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.domain.gacha.model.PackStock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackStockReactionTest {

    private fun reaction(
        phase: PackPhase,
        ordinaryUncut: Boolean = true,
        canOpen: Boolean = true,
        coversBundle: Boolean = canOpen,
        ownerChanged: Boolean = false,
        preparing: Boolean = false,
    ) = stockReaction(phase, ordinaryUncut, canOpen, coversBundle, ownerChanged, preparing)

    @Test fun `sachet ordinaire non coupe et stock vide ou inconnu le sachet est retire`() {
        assertEquals(StockReaction.WITHDRAW, reaction(PackPhase.SEALED_PACK, canOpen = false))
    }

    @Test fun `sachet ordinaire non coupe et changement de compte retire et prepare pour le nouveau`() {
        assertEquals(StockReaction.WITHDRAW_AND_PREPARE, reaction(PackPhase.SEALED_PACK, ownerChanged = true))
        assertEquals(StockReaction.WITHDRAW_AND_PREPARE, reaction(PackPhase.SEALED_PACK, canOpen = false, ownerChanged = true))
    }

    @Test fun `sachet couvert par le stock du meme proprietaire reste`() {
        assertEquals(StockReaction.NONE, reaction(PackPhase.SEALED_PACK))
    }

    @Test fun `pack deja coupe ou de bienvenue jamais retire`() {
        listOf(PackPhase.SEALED_PACK, PackPhase.CARD_REVEAL, PackPhase.SUMMARY).forEach { phase ->
            assertEquals("phase $phase", StockReaction.NONE, reaction(phase, ordinaryUncut = false, canOpen = false, ownerChanged = true))
        }
        listOf(PackPhase.CARD_REVEAL, PackPhase.SUMMARY).forEach { phase ->
            assertEquals("phase $phase", StockReaction.NONE, reaction(phase, canOpen = false, ownerChanged = true))
        }
    }

    @Test fun `attente de la recharge un pack revenu est prepare une seule fois`() {
        assertEquals(StockReaction.PREPARE, reaction(PackPhase.RECHARGING))
        assertEquals(StockReaction.NONE, reaction(PackPhase.RECHARGING, preparing = true))
        assertEquals(StockReaction.NONE, reaction(PackPhase.RECHARGING, canOpen = false))
    }

    @Test fun `preparation lancee pour l'ancien proprietaire est refaite`() {
        assertEquals(StockReaction.PREPARE, reaction(PackPhase.LOADING_POOL, preparing = true, ownerChanged = true))
        assertEquals(StockReaction.PREPARE, reaction(PackPhase.RECHARGING, preparing = true, ownerChanged = true))
    }

    @Test fun `chargement et erreur sans preparation rien ne se passe`() {
        listOf(PackPhase.LOADING_POOL, PackPhase.ERROR).forEach { phase ->
            assertEquals("phase $phase", StockReaction.NONE, reaction(phase, ownerChanged = true))
        }
    }

    @Test fun `groupe non coupe que le stock ne couvre plus redevient un pack seul`() {
        assertEquals(StockReaction.DROP_BUNDLE, reaction(PackPhase.SEALED_PACK, coversBundle = false))
    }

    @Test fun `groupe sans plus aucun pack ou changement de compte suit les regles du pack seul`() {
        assertEquals(StockReaction.WITHDRAW, reaction(PackPhase.SEALED_PACK, canOpen = false, coversBundle = false))
        assertEquals(StockReaction.WITHDRAW_AND_PREPARE, reaction(PackPhase.SEALED_PACK, coversBundle = false, ownerChanged = true))
    }

    @Test fun `groupe deja coupe jamais retire meme si le stock baisse`() {
        listOf(PackPhase.SEALED_PACK, PackPhase.CARD_REVEAL, PackPhase.SUMMARY).forEach { phase ->
            assertEquals("phase $phase", StockReaction.NONE, reaction(phase, ordinaryUncut = false, coversBundle = false))
        }
    }

    @Test fun `couverture du stock selon sa nature`() {
        assertFalse(PackStock.Unknown.covers(1))
        assertTrue(PackStock.Limited(3, 1L).covers(3))
        assertFalse(PackStock.Limited(2, 1L).covers(3))
    }
}
