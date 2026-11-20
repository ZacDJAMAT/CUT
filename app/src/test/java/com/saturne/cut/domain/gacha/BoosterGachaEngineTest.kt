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
        runBlocking { engine.openBoosterFromSqlPool(state, pool, hydrate) }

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
}
