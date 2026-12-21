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
    private val rules = PackRules.forPool(PackTier.STANDARD, pool)
    private val rarityOf: Map<Int, CardRarity> =
        pool.flatMap { (rarity, ids) -> ids.map { it to rarity } }.toMap()

    private val hydrate: suspend (List<Int>) -> List<CutCardModel> = { ids ->
        ids.map { CutCardModel(id = it.toString(), name = "#$it", kind = CardKind.MOVIE, rarity = rarityOf.getValue(it)) }
    }

    private fun open(
        engine: BoosterGachaEngine,
        state: PlayerGachaState,
        packPool: Map<CardRarity, List<Int>> = pool,
        packRules: PackRules = rules,
    ) = runBlocking { engine.openBoosterFromSqlPool(state, packPool, packRules, hydrateCards = hydrate) }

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
    fun `each tier respects its guaranteed rarity`() {
        PackTier.entries.forEachIndexed { index, tier ->
            val engine = BoosterGachaEngine(Random(10 + index))
            val tierRules = PackRules.forPool(tier, pool)
            repeat(5_000) {
                val result = open(engine, PlayerGachaState(), packRules = tierRules)
                assertTrue(tier.name, result.cards.any { it.rarity >= tier.guaranteed })
            }
        }
    }

    @Test
    fun `card rarity frequencies match the displayed chances`() {
        // Hors god pack et garantie, les quatre premières cartes suivent la table : on mesure toutes les cartes non
        // touchées par la garantie en tirant directement la table du moteur
        PackTier.entries.forEach { tier ->
            val tierRules = PackRules.forPool(tier, pool)
            val random = Random(tier.ordinal + 100)
            val rolls = 100_000
            val counts = List(rolls) { tierRules.cardTable.roll(random) }.groupingBy { it }.eachCount()
            PackOdds(tierRules).cardChancesPercent().forEach { (rarity, percent) ->
                val observed = 100f * (counts[rarity] ?: 0) / rolls
                assertEquals("${tier.name} ${rarity.name}", percent, observed, 0.4f)
            }
        }
    }

    @Test
    fun `a pool without mythic never yields a mythic`() {
        val noMythic = pool + (CardRarity.MYTHIC to emptyList())
        PackTier.entries.forEach { tier ->
            val engine = BoosterGachaEngine(Random(20 + tier.ordinal))
            val tierRules = PackRules.forPool(tier, noMythic)
            var godPacks = 0
            repeat(20_000) {
                val result = open(engine, PlayerGachaState(), noMythic, tierRules)
                assertTrue(result.cards.none { it.rarity == CardRarity.MYTHIC })
                assertEquals(BoosterGachaEngine.CARDS_PER_PACK, result.cards.size)
                if (result.isGodPack) godPacks++
            }
            assertTrue("des god packs ont eu lieu", godPacks > 0)
        }
    }

    @Test
    fun `god packs come from the god pack roll and contain only epic or better`() {
        val engine = BoosterGachaEngine(Random(3))
        var godPacks = 0
        var allEpicNotGod = 0
        // Rubis : beaucoup de packs normaux n'ont que des Épique ou mieux, sans être des god packs
        val ruby = PackRules.forPool(PackTier.RUBY, pool)
        repeat(20_000) {
            val result = open(engine, PlayerGachaState(), packRules = ruby)
            if (result.isGodPack) {
                godPacks++
                assertTrue(result.cards.all { it.rarity >= CardRarity.EPIC })
            } else if (result.cards.all { it.rarity >= CardRarity.EPIC }) {
                allEpicNotGod++
            }
        }
        // 1 % de god packs : environ 200 sur 20 000
        assertTrue("god packs : $godPacks", godPacks in 120..280)
        assertTrue("packs Épique+ sans jet god pack : $allEpicNotGod", allEpicNotGod > 0)
    }

    @Test
    fun `excluded ids outside the pool change nothing at equal seed`() {
        val plain = BoosterGachaEngine(Random(7))
        val excluding = BoosterGachaEngine(Random(7))
        val outside = setOf(-1, -2, 999_999)
        var state = PlayerGachaState()
        repeat(2_000) {
            val expected = open(plain, state)
            val actual = runBlocking { excluding.openBoosterFromSqlPool(state, pool, rules, outside, hydrate) }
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
            val result = runBlocking { engine.openBoosterFromSqlPool(PlayerGachaState(), pool, rules, excluded, hydrate) }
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
