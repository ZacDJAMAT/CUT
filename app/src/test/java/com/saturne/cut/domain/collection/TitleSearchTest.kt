package com.saturne.cut.domain.collection

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitleSearchTest {

    /** Interprète un motif GLOB comme SQLite (classes `[...]`, `*`), pour vérifier ce que la base trouvera. */
    private fun glob(pattern: String, text: String): Boolean {
        val regex = buildString {
            var i = 0
            while (i < pattern.length) {
                when (val c = pattern[i]) {
                    '*' -> append(".*")
                    '?' -> append('.')
                    '[' -> {
                        val end = pattern.indexOf(']', i + 2)
                        append('[').append(pattern.substring(i + 1, end).map { if (it.isLetterOrDigit()) "$it" else "\\$it" }.joinToString("")).append(']')
                        i = end
                    }
                    else -> append(Regex.escape(c.toString()))
                }
                i++
            }
        }
        return Regex(regex, RegexOption.DOT_MATCHES_ALL).matches(text)
    }

    @Test
    fun `aste trouve Asterix avec ou sans accent`() {
        assertTrue(glob(TitleSearch.globPattern("aste"), "Astérix et Obélix"))
        assertTrue(glob(TitleSearch.globPattern("astérix"), "ASTERIX"))
        assertTrue(glob(TitleSearch.globPattern("LEON"), "Léon"))
        assertFalse(glob(TitleSearch.globPattern("aste"), "Alien"))
    }

    @Test
    fun `les caracteres speciaux de GLOB sont pris a la lettre`() {
        assertEquals("*[*][?][[]*", TitleSearch.globPattern("*?["))
        assertTrue(glob(TitleSearch.globPattern("what?"), "What?"))
        assertFalse(glob(TitleSearch.globPattern("a*z"), "abcz"))
    }

    @Test
    fun `la comparaison en memoire ignore accents et casse`() {
        assertTrue(TitleSearch.matches("Amélie", " AMELIE "))
        assertTrue(TitleSearch.matches("Le Fabuleux Destin", ""))
        assertFalse(TitleSearch.matches("Dune", "amelie"))
    }
}
