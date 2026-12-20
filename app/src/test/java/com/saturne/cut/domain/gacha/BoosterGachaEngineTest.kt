package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardKind
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BoosterGachaEngineTest {

    private val pool: Map<CardRarity, List<Int>> = CardRarity.entries.associateWith { rarity ->
        List(40) { rarity.ordinal * 1000 + it }
    }
    private val rarityOf: Map<Int, CardRarity> =
        pool.flatMap { (rarity, ids) -> ids.map { it to rarity } }.toMap()

    private val hydrate: suspend (List<Int>) -> List<CutCardModel> = { ids ->
        ids.map { CutCardModel(id = it.toString(), name = "#$it", kind = CardKind.MOVIE, rarity = rarityOf.getValue(it)) }
    }

    private fun open(engine: BoosterGachaEngine, state: PlayerGachaState) =
        runBlocking { engine.openBoosterFromSqlPool(state, pool, hydrateCards = hydrate) }

    @Test
    fun `every pack has five distinct cards and never only commons`() {
        val engine = BoosterGachaEngine(Random(1))
        var state = PlayerGachaState()
        repeat(3_000) {
            val result = open(engine, state)
            state = result.updatedState
            val ids = result.cards.map { it.id }
            assertEquals(BoosterGachaEngine.CARDS_PER_PACK, ids.size)
            assertEquals(ids.size, ids.toSet().size)
            assertTrue(result.cards.any { it.rarity > CardRarity.COMMON })
        }
        assertEquals(3_000, state.totalPacksOpened)
    }

    @Test
    fun `epic pity forces an epic or better`() {
        val engine = BoosterGachaEngine(Random(2))
        repeat(200) {
            val result = open(engine, PlayerGachaState(packsSinceLastEpic = PityRules.EPIC_THRESHOLD))
            assertTrue(result.cards.any { it.rarity >= CardRarity.EPIC })
            assertEquals(0, result.updatedState.packsSinceLastEpic)
        }
    }

    @Test
    fun `god packs contain only epic or better cards`() {
        val engine = BoosterGachaEngine(Random(3))
        repeat(20_000) {
            val result = open(engine, PlayerGachaState())
            if (result.isGodPack) assertTrue(result.cards.all { it.rarity >= CardRarity.EPIC })
        }
    }

    @Test
    fun `excluded ids outside the pool change nothing at equal seed`() {
        val plain = BoosterGachaEngine(Random(7))
        val excluding = BoosterGachaEngine(Random(7))
        val outside = setOf(-1, -2, 999_999)
        var state = PlayerGachaState()
        repeat(2_000) {
            val expected = open(plain, state)
            val actual = runBlocking { excluding.openBoosterFromSqlPool(state, pool, outside, hydrate) }
            assertEquals(expected, actual)
            state = expected.updatedState
        }
    }

    @Test
    fun `excluded ids are never drawn`() {
        val engine = BoosterGachaEngine(Random(8))
        // Toutes les cartes de chaque rareté sauf 5 : les exclusions couvrent presque tout le pool
        val excluded = pool.values.flatMap { it.drop(5) }.toSet()
        repeat(2_000) {
            val result = runBlocking { engine.openBoosterFromSqlPool(PlayerGachaState(), pool, excluded, hydrate) }
            assertTrue(result.cards.none { it.id.toInt() in excluded })
            assertEquals(BoosterGachaEngine.CARDS_PER_PACK, result.cards.map { it.id }.toSet().size)
        }
    }

    @Test
    fun `fallback avoids taken ids while others remain`() {
        val engine = BoosterGachaEngine(Random(9))
        val tiny = mapOf(CardRarity.COMMON to listOf(1, 2), CardRarity.EPIC to listOf(3))
        repeat(200) {
            assertEquals(3, engine.fallbackId(CardRarity.MYTHIC, tiny, taken = emptySet()))
            assertEquals(2, engine.fallbackId(CardRarity.MYTHIC, tiny, taken = setOf(1, 3)))
        }
    }
}
