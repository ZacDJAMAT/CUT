package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.deck.DeckBuilder
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class StarterPackDrawTest {

    /** Peu de cartes par groupe : les collisions entre cases et entre packs arrivent souvent. */
    private val catalog = StarterCatalog(perGroup = 3)

    /** Les trois packs, comme le ViewModel les tire l'un après l'autre : les cartes déjà sorties sont exclues. */
    private fun drawAll(seed: Int, catalog: StarterCatalog = this.catalog): List<List<Int>> {
        val draw = StarterPackDraw(Random(seed))
        val taken = mutableSetOf<Int>()
        return StarterPacks.PACKS.map { recipe ->
            draw.draw(recipe, catalog::candidates, catalog.pool, taken).also { taken += it }
        }
    }

    @Test
    fun `chaque carte respecte la rarete le type et le cout de sa case`() {
        repeat(200) { seed ->
            drawAll(seed).zip(StarterPacks.PACKS).forEach { (ids, recipe) ->
                ids.zip(recipe).forEach { (id, slot) ->
                    val card = catalog.byId.getValue(id)
                    assertEquals(slot.rarity, card.rarity)
                    assertEquals(slot.kind, card.kind)
                    assertTrue(card.cost <= (slot.maxCost ?: Int.MAX_VALUE))
                }
            }
        }
    }

    @Test
    fun `aucune carte en double sur les trois packs`() {
        repeat(500) { seed ->
            val ids = drawAll(seed).flatten()
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    @Test
    fun `une carte exclue ne sort jamais`() {
        val recipe = listOf(StarterSlot(CardRarity.COMMON, CardKind.MOVIE, maxCost = 1))
        val all = catalog.candidates(recipe.single())
        val excluded = all.drop(1).toSet()
        repeat(50) { seed ->
            assertEquals(listOf(all.first()), StarterPackDraw(Random(seed)).draw(recipe, catalog::candidates, catalog.pool, excluded))
        }
    }

    @Test
    fun `meme graine meme tirage, graines differentes cartes differentes`() {
        assertEquals(drawAll(42), drawAll(42))
        val big = StarterCatalog(perGroup = 50)
        assertNotEquals(drawAll(1, big), drawAll(2, big))
    }

    @Test
    fun `case vide sous son plafond de cout repli sur la meme rarete et le meme type`() {
        val slot = StarterSlot(CardRarity.EPIC, CardKind.DIRECTOR, maxCost = 3)
        // Plus aucune épique réalisateur de coût 3 : seules restent celles de coût 4
        val withoutCost3 = { s: StarterSlot -> catalog.candidates(s).filter { catalog.byId.getValue(it).cost > 3 } }
        val id = StarterPackDraw(Random(7)).draw(listOf(slot), withoutCost3, catalog.pool).single()
        val card = catalog.byId.getValue(id)
        assertEquals(CardRarity.EPIC, card.rarity)
        assertEquals(CardKind.DIRECTOR, card.kind)
    }

    @Test
    fun `aucune carte du type repli du moteur dans la rarete`() {
        val slot = StarterSlot(CardRarity.LEGENDARY, CardKind.MOVIE)
        val id = StarterPackDraw(Random(7)).draw(listOf(slot), { emptyList() }, catalog.pool).single()
        assertTrue(catalog.byId.getValue(id).rarity >= CardRarity.EPIC)
    }

    @Test
    fun `les trois packs permettent toujours un premier deck`() {
        repeat(1000) { seed ->
            val owned = drawAll(seed).flatten().map { catalog.byId.getValue(it).toDeckCard() }
            assertTrue("graine $seed", DeckBuilder.canComplete(emptyList(), owned))
        }
    }
}
