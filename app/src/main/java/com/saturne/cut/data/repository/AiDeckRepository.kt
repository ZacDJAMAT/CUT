package com.saturne.cut.data.repository

import android.content.Context
import com.saturne.cut.data.local.CutDatabase
import com.saturne.cut.data.local.MediaTypeCode
import com.saturne.cut.data.local.battleId
import com.saturne.cut.data.local.toBattleDef
import com.saturne.cut.data.local.toVisual
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.OpponentDeckSource
import com.saturne.cut.domain.battle.fixtures.CardVisuals
import com.saturne.cut.domain.battle.fixtures.NamedDeck
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.deck.DeckCard
import com.saturne.cut.domain.deck.DeckGenerator
import com.saturne.cut.domain.deck.DeckPool
import com.saturne.cut.domain.deck.PoolEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** Decks de l'IA tirés du catalogue (CineClap/05-architecture/plan-ia.md). Le catalogue n'est lu qu'une fois. */
class AiDeckRepository(context: Context) : OpponentDeckSource {
    private val dao by lazy { CutDatabase.create(context).cardDao() }
    private val mutex = Mutex()
    private var pool: DeckPool? = null

    override suspend fun draw(level: DifficultyLevel, random: Random): NamedDeck? = withContext(Dispatchers.IO) {
        val chosen = DeckGenerator.generate(loadPool(), level.recipe, random)
        val ids = chosen.map { it.id }
        val byId = dao.byIds(ids).associateBy { it.id }
        val entities = ids.mapNotNull { byId[it] }
        if (entities.size != ids.size) return@withContext null
        val links = dao.linksAmong(ids).groupBy({ it.personCardId }, { it.workCardId })
        val defs = entities.map { it.toBattleDef(castingWorkIds = links[it.id].orEmpty()) ?: return@withContext null }
        CardVisuals.register(entities.associate { battleId(it.id) to it.toVisual() })
        NamedDeck("ai-level-${level.number}", "IA niveau ${level.number}", tier = 0, cards = defs)
    }

    private suspend fun loadPool(): DeckPool = mutex.withLock {
        pool ?: run {
            val links = dao.allLinks().groupBy({ it.personCardId }, { it.workCardId })
            val mythicRarity = CardRarity.MYTHIC.ordinal + 1
            DeckPool.fromNotoriety(
                dao.battlePool().map {
                    val card = DeckCard(it.id, it.mediaType == MediaTypeCode.PERSON, it.cost, it.rarityId == mythicRarity)
                    PoolEntry(card, it.notorietyScore ?: 0.0, it.sagaId, links[it.id].orEmpty())
                },
            ).also { pool = it }
        }
    }
}
