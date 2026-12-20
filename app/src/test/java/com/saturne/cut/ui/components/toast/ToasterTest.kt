package com.saturne.cut.ui.components.toast

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ToasterTest {
    @Test
    fun `le dernier toast remplace le courant sans appeler son onDismiss`() {
        val toaster = Toaster()
        var dismissed = 0
        val first = Toast("un", onDismiss = { dismissed++ })
        val second = Toast("deux")
        toaster.show(first)
        toaster.show(second)
        assertSame(second, toaster.current)
        toaster.dismiss(first)
        assertEquals(0, dismissed)
        assertSame(second, toaster.current)
    }

    @Test
    fun `la fin du toast appelle onDismiss une seule fois`() {
        val toaster = Toaster()
        var dismissed = 0
        val toast = Toast("un", onDismiss = { dismissed++ })
        toaster.show(toast)
        toaster.dismiss(toast)
        toaster.dismiss(toast)
        assertNull(toaster.current)
        assertEquals(1, dismissed)
    }

    @Test
    fun `l'action part sans onDismiss`() {
        val toaster = Toaster()
        var acted = 0
        var dismissed = 0
        val toast = Toast("erreur", ToastKind.ERROR, "Réessayer", onAction = { acted++ }, onDismiss = { dismissed++ })
        toaster.show(toast)
        toaster.act(toast)
        assertNull(toaster.current)
        assertEquals(1, acted)
        assertEquals(0, dismissed)
    }

    @Test
    fun `chaque affichage compte, même pour un texte identique`() {
        val toaster = Toaster()
        toaster.show("même texte")
        toaster.show("même texte")
        assertEquals(2, toaster.shown)
    }
}
