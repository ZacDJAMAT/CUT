package com.saturne.cut.domain.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayNameRulesTest {

    @Test
    fun `le nettoyage retire les espaces superflus`() {
        assertEquals("Jean Luc", DisplayNameRules.clean("  Jean    Luc \n"))
    }

    @Test
    fun `les bornes de longueur sont incluses`() {
        assertNull(DisplayNameRules.validate("abc"))
        assertNull(DisplayNameRules.validate("a".repeat(20)))
        assertEquals(DisplayNameIssue.TOO_SHORT, DisplayNameRules.validate("ab"))
        assertEquals(DisplayNameIssue.TOO_LONG, DisplayNameRules.validate("a".repeat(21)))
    }

    @Test
    fun `la longueur est mesuree apres nettoyage`() {
        assertEquals(DisplayNameIssue.TOO_SHORT, DisplayNameRules.validate("   ab   "))
        assertEquals(DisplayNameIssue.TOO_SHORT, DisplayNameRules.validate(""))
    }

    @Test
    fun `le pseudo par defaut vient du debut de l'adresse`() {
        assertEquals("jeandupontcut", DisplayNameRules.defaultFor("jean.dupont+cut@exemple.fr"))
        assertEquals("Zoé_42", DisplayNameRules.defaultFor("Zoé_42@exemple.fr"))
    }

    @Test
    fun `le pseudo par defaut est tronque a la longueur maximale`() {
        val name = DisplayNameRules.defaultFor("${"x".repeat(40)}@exemple.fr")
        assertEquals(DisplayNameRules.MAX_LENGTH_CHARS, name.length)
    }

    @Test
    fun `la longueur se compte en caracteres Unicode comme dans les regles Firestore`() {
        // Trois emojis = 6 unités UTF-16 mais 3 caractères : valide
        assertNull(DisplayNameRules.validate("🎬🎬🎬"))
        assertEquals(DisplayNameIssue.TOO_SHORT, DisplayNameRules.validate("🎬🎬"))
        assertNull(DisplayNameRules.validate("🎬".repeat(20)))
        assertEquals(DisplayNameIssue.TOO_LONG, DisplayNameRules.validate("🎬".repeat(21)))
    }

    @Test
    fun `l'initiale est le premier caractere en majuscule, sans couper un emoji`() {
        assertEquals("É", DisplayNameRules.initialOf("  élodie"))
        assertEquals("🎬", DisplayNameRules.initialOf("🎬cinéma"))
        assertNull(DisplayNameRules.initialOf("   "))
    }

    @Test
    fun `une adresse inexploitable donne le pseudo de repli`() {
        assertEquals(DisplayNameRules.FALLBACK_NAME, DisplayNameRules.defaultFor("ab@exemple.fr"))
        assertEquals(DisplayNameRules.FALLBACK_NAME, DisplayNameRules.defaultFor("...@exemple.fr"))
        assertEquals(DisplayNameRules.FALLBACK_NAME, DisplayNameRules.defaultFor(""))
    }

    @Test
    fun `le nom Google devient le pseudo par defaut, nettoye`() {
        assertEquals("Ana de Armas", DisplayNameRules.defaultFor("ana@gmail.com", "  Ana \t de   Armas "))
        // Apostrophes et accents gardés : c'est le nom choisi par la personne
        assertEquals("Zoë O'Neil", DisplayNameRules.defaultFor("zoe@gmail.com", "Zoë O'Neil"))
    }

    @Test
    fun `les caracteres invisibles du nom Google disparaissent sans couper le nom`() {
        assertEquals("Ana", DisplayNameRules.defaultFor("x@gmail.com", "\u200BA\u200Dna\u200E"))
        assertEquals("Ana Lou", DisplayNameRules.defaultFor("x@gmail.com", "Ana\u2028 Lou\u2029"))
        // Rien de visible : repli sur l'e-mail
        assertEquals("ana", DisplayNameRules.defaultFor("ana@gmail.com", " \u200B\uFEFF "))
    }

    @Test
    fun `un nom Google trop long est tronque a la longueur maximale`() {
        val name = DisplayNameRules.defaultFor("x@gmail.com", "Maximilien-Alexandre de la Tour")
        assertEquals("Maximilien-Alexandre", name)
        assertNull(DisplayNameRules.validate(name))
    }

    @Test
    fun `sans nom Google exploitable le pseudo vient de l'e-mail`() {
        assertEquals("ana", DisplayNameRules.defaultFor("ana@gmail.com", null))
        assertEquals("ana", DisplayNameRules.defaultFor("ana@gmail.com", " A "))
        assertEquals("ana", DisplayNameRules.defaultFor("ana@gmail.com", "\u0000\u0007"))
    }
}
