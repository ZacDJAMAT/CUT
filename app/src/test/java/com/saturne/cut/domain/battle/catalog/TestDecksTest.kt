package com.saturne.cut.domain.battle.catalog

import com.saturne.cut.domain.battle.catalog.*
import com.saturne.cut.domain.battle.model.*
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.*
import org.junit.Test

/** CineClap/03-stats/calcul-stats.md sections 3 et 5 ; CineClap/02-regles/composition-decks.md. */
class TestDecksTest {
    @Test fun catalogMatchesStatTables() {
        val expected = mapOf(
            'T' to listOf(1 to 8, 2 to 16, 3 to 24, 4 to 32, 8 to 40),
            'E' to listOf(2 to 5, 4 to 10, 6 to 15, 11 to 20, 21 to 25),
            'C' to listOf(3 to 2, 7 to 4, 10 to 6, 18 to 8, 33 to 10),
        )
        for ((prefix, rows) in expected) rows.forEachIndexed { i, (atk, pv) ->
            val f = TestCardCatalog.film("$prefix${i + 1}")
            assertEquals(i + 1, f.cost); assertEquals(atk, f.atk); assertEquals(pv, f.pv)
        }
        assertEquals(listOf(1, 2, 2, 3, 4), (1..5).map { (TestCardCatalog.card("A$it") as PersonDef).bonus })
        assertEquals(listOf(2, 3, 4, 6, 8), (1..5).map { (TestCardCatalog.card("R$it") as PersonDef).bonus })
        assertEquals(1, TestCardCatalog.all.count { it.rarity == CardRarity.EPIC })
    }

    @Test fun decksAreValid() {
        for (deck in listOf(TestDecks.PALIER_1, TestDecks.FULL_CURVE)) {
            assertEquals(12, deck.size)
            assertEquals(12, deck.map { it.id }.toSet().size)
            assertEquals(4, deck.count { it.kind.isPerson })
        }
        assertTrue(TestDecks.PALIER_1.all { it.cost <= 3 && it.rarity <= CardRarity.RARE })
    }

    @Test fun castingLinks() {
        fun links(id: String) = (TestCardCatalog.card(id) as PersonDef).castingLinks
        assertEquals(setOf("E2", "C3"), links("A2"))
        assertEquals(setOf("T3"), links("R3"))
        assertEquals(setOf("E4"), links("A4"))
        assertEquals(setOf("C5"), links("R5"))
    }

    @Test fun profiles() {
        assertEquals(StatProfile.TANK, StatProfile.profileOf(TestCardCatalog.card("T2")))
        assertEquals(StatProfile.GLASS_CANNON, StatProfile.profileOf(TestCardCatalog.card("C2")))
        assertNull(StatProfile.profileOf(TestCardCatalog.card("A2")))
    }
}
