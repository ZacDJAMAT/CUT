package com.saturne.cut.ui.screens.packopening

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PackOpeningBackTest {

    private fun action(
        phase: PackPhase,
        isPackExiting: Boolean = false,
        isAutoSkipping: Boolean = false,
        isSendingToCatalog: Boolean = false,
    ) = packBackAction(phase, isPackExiting, isAutoSkipping, isSendingToCatalog)

    @Test
    fun `revelation pendant la sortie du sachet le retour est absorbe`() {
        assertEquals(PackBackAction.CONSUME, action(PackPhase.CARD_REVEAL, isPackExiting = true))
    }

    @Test
    fun `revelation pendant le saut un second retour est absorbe`() {
        assertEquals(PackBackAction.CONSUME, action(PackPhase.CARD_REVEAL, isAutoSkipping = true))
    }

    @Test
    fun `revelation sortie du sachet et saut ensemble le retour est absorbe`() {
        assertEquals(PackBackAction.CONSUME, action(PackPhase.CARD_REVEAL, isPackExiting = true, isAutoSkipping = true))
    }

    @Test
    fun `revelation au repos le retour passe au bilan`() {
        assertEquals(PackBackAction.SKIP_TO_SUMMARY, action(PackPhase.CARD_REVEAL))
    }

    @Test
    fun `revelation l'envoi vers la collection n'influe pas`() {
        assertEquals(PackBackAction.SKIP_TO_SUMMARY, action(PackPhase.CARD_REVEAL, isSendingToCatalog = true))
    }

    @Test
    fun `bilan pendant l'envoi le retour est absorbe`() {
        assertEquals(PackBackAction.CONSUME, action(PackPhase.SUMMARY, isSendingToCatalog = true))
    }

    @Test
    fun `bilan au repos le retour envoie les cartes dans la collection`() {
        assertEquals(PackBackAction.SEND_TO_COLLECTION, action(PackPhase.SUMMARY))
    }

    @Test
    fun `bilan les etats de revelation n'influent pas`() {
        assertEquals(
            PackBackAction.SEND_TO_COLLECTION,
            action(PackPhase.SUMMARY, isPackExiting = true, isAutoSkipping = true),
        )
    }

    @Test
    fun `attente de la recharge le retour quitte l'ecran comme ailleurs`() {
        assertNull(action(PackPhase.RECHARGING))
    }

    @Test
    fun `hors revelation et bilan le retour n'est pas intercepte`() {
        listOf(PackPhase.LOADING_POOL, PackPhase.ERROR, PackPhase.RECHARGING, PackPhase.SEALED_PACK).forEach { phase ->
            assertNull("phase $phase", action(phase))
            assertNull("phase $phase, drapeaux levés", action(phase, true, true, true))
        }
    }
}
