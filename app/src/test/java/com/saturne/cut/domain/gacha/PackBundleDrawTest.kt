package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class PackBundleDrawTest {

    private val pool: Map<CardRarity, List<Int>> = CardRarity.entries.associateWith { rarity ->
        List(60) { rarity.ordinal * 1000 + it }
    }
    private val rarityOf: Map<Int, CardRarity> = pool.flatMap { (rarity, ids) -> ids.map { it to rarity } }.toMap()
    private val hydrate: suspend (List<Int>) -> List<CutCardModel> = { ids ->
        ids.map { CutCardModel(id = it.toString(), name = "#$it", kind = CardKind.MOVIE, rarity = rarityOf.getValue(it)) }
    }

    private fun first(engine: BoosterGachaEngine, state: PlayerGachaState): BoosterPackResult =
        runBlocking { engine.openBoosterFromSqlPool(state, pool, hydrateCards = hydrate) }

    @Test fun `zero pack de plus rend le premier pack seul`() {
        val engine = BoosterGachaEngine(Random(1))
        val pack = first(engine, PlayerGachaState())
        val bundle = runBlocking { drawBundle(engine, pack, 0, pool, hydrate) }
        assertEquals(listOf(pack), bundle.packs)
        assertSame(pack, bundle.asRevealPack())
    }

    @Test fun `la pity s'enchaine comme des ouvertures successives`() {
        val engine = BoosterGachaEngine(Random(2))
        repeat(300) {
            val start = PlayerGachaState(packsSinceLastRare = 27, packsSinceLastEpic = 147, totalPacksOpened = 10)
            val pack = first(engine, start)
            val bundle = runBlocking { drawBundle(engine, pack, 4, pool, hydrate) }
            assertEquals(5, bundle.packs.size)
            var expected = start
            bundle.packs.forEach { p ->
                val best = p.packGlowRarity
                expected = expected.copy(
                    totalPacksOpened = expected.totalPacksOpened + 1,
                    packsSinceLastRare = if (best >= CardRarity.RARE) 0 else expected.packsSinceLastRare + 1,
                    packsSinceLastEpic = if (best >= CardRarity.EPIC) 0 else expected.packsSinceLastEpic + 1,
                    ownedCardIds = expected.ownedCardIds + p.cards.map { it.id.toInt() },
                )
                assertEquals(expected, p.updatedState)
            }
            assertEquals(expected, bundle.finalState)
        }
    }

    @Test fun `la pity rare a 29 force une rare dans le pack ou elle tombe`() {
        val engine = BoosterGachaEngine(Random(3))
        repeat(200) {
            val pack = first(engine, PlayerGachaState(packsSinceLastRare = PityRules.RARE_THRESHOLD - 1))
            val bundle = runBlocking { drawBundle(engine, pack, 1, pool, hydrate) }
            val second = bundle.packs[1]
            // Le premier pack sans rare porte le compteur au seuil : le second en a forcément une
            if (pack.packGlowRarity < CardRarity.RARE) assertTrue(second.cards.any { it.rarity >= CardRarity.RARE })
        }
    }

    @Test fun `une carte ne sort qu'une fois dans le groupe`() {
        val engine = BoosterGachaEngine(Random(4))
        repeat(500) {
            val bundle = runBlocking { drawBundle(engine, first(engine, PlayerGachaState()), 4, pool, hydrate) }
            val ids = bundle.cards.map { it.id }
            assertEquals(25, ids.size)
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    @Test fun `meme graine meme groupe`() {
        fun draw(): List<String> {
            val engine = BoosterGachaEngine(Random(5))
            return runBlocking { drawBundle(engine, first(engine, PlayerGachaState()), 3, pool, hydrate) }.cards.map { it.id }
        }
        assertEquals(draw(), draw())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `nombre negatif refuse`() {
        val engine = BoosterGachaEngine(Random(6))
        runBlocking { drawBundle(engine, first(engine, PlayerGachaState()), -1, pool, hydrate) }
    }
}
