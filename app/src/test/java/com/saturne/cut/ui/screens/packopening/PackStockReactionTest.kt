package com.saturne.cut.ui.screens.packopening

import org.junit.Assert.assertEquals
import org.junit.Test

class PackStockReactionTest {

    private fun reaction(
        phase: PackPhase,
        ordinaryUncut: Boolean = true,
        canOpen: Boolean = true,
        ownerChanged: Boolean = false,
        preparing: Boolean = false,
    ) = stockReaction(phase, ordinaryUncut, canOpen, ownerChanged, preparing)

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
}
