package com.saturne.cut.ui.screens.profile.showcase

import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import org.junit.Assert.assertEquals
import org.junit.Test

class ShowcaseEditorSearchTest {

    private fun card(name: String) = CutCardModel(id = name, name = name, kind = CardKind.MOVIE, rarity = CardRarity.entries.first())

    @Test
    fun `la recherche ignore accents et casse`() {
        val state = ShowcaseEditorUiState(cards = listOf(card("Amélie"), card("Léon"), card("Dune")), query = " AMELIE ")
        assertEquals(listOf("Amélie"), state.visibleCards.map { it.name })
        assertEquals(listOf("Léon"), state.copy(query = "léon").visibleCards.map { it.name })
    }
}
