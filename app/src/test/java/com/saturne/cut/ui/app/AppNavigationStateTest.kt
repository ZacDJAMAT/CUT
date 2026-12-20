package com.saturne.cut.ui.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNavigationStateTest {

    @Test
    fun `la barre a cinq onglets fixes dans l'ordre`() {
        assertEquals(listOf(AppTab.BOOSTERS, AppTab.SHOP, AppTab.COLLECTION, AppTab.COMBAT, AppTab.PROFILE), AppTab.entries.toList())
    }

    @Test
    fun `retour ne s'intercepte pas sur les boosters`() {
        assertFalse(rootBackEnabled(AppTab.BOOSTERS, inGame = false))
    }

    @Test
    fun `retour ramene aux boosters depuis les autres onglets hors partie`() {
        listOf(AppTab.SHOP, AppTab.COLLECTION, AppTab.COMBAT, AppTab.PROFILE).forEach { tab ->
            assertTrue("onglet $tab", rootBackEnabled(tab, inGame = false))
        }
        assertEquals(AppTab.BOOSTERS, ROOT_BACK_TARGET)
    }

    @Test
    fun `pendant une partie le retour est laisse a l'ecran de combat`() {
        assertFalse(rootBackEnabled(AppTab.COMBAT, inGame = true))
    }

    @Test
    fun `sur les boosters le retour n'est jamais intercepte, meme avec inGame`() {
        assertFalse(rootBackEnabled(AppTab.BOOSTERS, inGame = true))
    }

    @Test
    fun `inGame desactive le retour racine quel que soit l'onglet`() {
        // inGame n'est vrai en pratique que sur Combat ; la fonction ne regarde pas l'onglet dans ce cas
        assertFalse(rootBackEnabled(AppTab.COLLECTION, inGame = true))
    }

    @Test
    fun `la coque consomme l'inset du bas pour boosters, collection et profil`() {
        assertTrue(tabOwnsShellInsets(AppTab.BOOSTERS))
        assertTrue(tabOwnsShellInsets(AppTab.SHOP))
        assertTrue(tabOwnsShellInsets(AppTab.COLLECTION))
        assertTrue(tabOwnsShellInsets(AppTab.PROFILE))
    }

    @Test
    fun `combat garde ses insets inchanges`() {
        assertFalse(tabOwnsShellInsets(AppTab.COMBAT))
    }
}
