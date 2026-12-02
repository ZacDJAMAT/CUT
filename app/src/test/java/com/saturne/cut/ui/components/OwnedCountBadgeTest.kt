package com.saturne.cut.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class OwnedCountBadgeTest {

    @Test
    fun `une nouvelle carte affiche NOUVELLE, meme a un seul exemplaire`() {
        assertEquals(OwnedCountLabel.New, ownedCountLabel(count = 1, isNew = true))
    }

    @Test
    fun `la nouveaute prime sur le nombre d'exemplaires`() {
        assertEquals(OwnedCountLabel.New, ownedCountLabel(count = 4, isNew = true))
    }

    @Test
    fun `une carte possedee affiche son nombre d'exemplaires`() {
        assertEquals(OwnedCountLabel.Count(1), ownedCountLabel(count = 1, isNew = false))
        assertEquals(OwnedCountLabel.Count(12), ownedCountLabel(count = 12, isNew = false))
    }

    @Test
    fun `une carte non possedee n'affiche rien`() {
        assertEquals(OwnedCountLabel.Hidden, ownedCountLabel(count = 0, isNew = false))
    }

    @Test
    fun `un compte negatif est traite comme non possede`() {
        assertEquals(OwnedCountLabel.Hidden, ownedCountLabel(count = -1, isNew = false))
    }
}
