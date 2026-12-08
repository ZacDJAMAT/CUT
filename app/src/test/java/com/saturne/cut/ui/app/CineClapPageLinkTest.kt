package com.saturne.cut.ui.app

import com.saturne.cut.domain.tutorial.CineClapPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CineClapPageLinkTest {
    @Test fun demandeAtteinte_estEffacee() {
        val link = CineClapPageLink()
        link.onPageChange(CineClapPage.BATTLE)
        link.request(CineClapPage.DECK)
        assertEquals(CineClapPage.DECK, link.request)
        link.onPageChange(CineClapPage.DECK)
        assertNull(link.request)
        assertEquals(CineClapPage.DECK, link.current)
    }

    @Test fun pageDejaAffichee_nEstPasDemandee() {
        val link = CineClapPageLink()
        link.onPageChange(CineClapPage.BATTLE)
        link.request(CineClapPage.BATTLE)
        // Sinon la demande resterait et ramènerait à la Bataille au prochain retour sur le hub
        assertNull(link.request)
    }

    @Test fun nouvelleDemande_remplaceLAncienne() {
        val link = CineClapPageLink()
        link.onPageChange(null)
        link.request(CineClapPage.DECK)
        link.request(CineClapPage.BATTLE)
        assertEquals(CineClapPage.BATTLE, link.request)
    }

    /** Défilement coupé par un glissement : la demande est effacée, une demande plus récente reste. */
    @Test fun demandeInterrompue_estEffacee_saufSiRemplacee() {
        val link = CineClapPageLink()
        link.onPageChange(CineClapPage.BATTLE)
        link.request(CineClapPage.DECK)
        link.onRequestHandled(CineClapPage.DECK)
        assertNull(link.request)
        link.request(CineClapPage.DECK)
        link.onPageChange(null)
        link.request(CineClapPage.BATTLE)
        link.onRequestHandled(CineClapPage.DECK)
        assertEquals(CineClapPage.BATTLE, link.request)
    }
}
