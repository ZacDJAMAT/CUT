package com.saturne.cut.data.local

import kotlin.random.Random

/**
 * Tirage pondéré : on choisit d'abord la rareté selon `rarities.drop_weight`, puis une carte
 * uniformément dans cette rareté. Les listes d'IDs (≈ 50 Ko au total) sont chargées une fois
 * depuis l'index couvrant, ce qui évite un ORDER BY RANDOM() ou un OFFSET par tirage.
 */
class CardDrawer(private val dao: CardDao, private val random: Random = Random.Default) {
    private var weights: List<RarityEntity>? = null
    private val idsByRarity = HashMap<Int, List<Int>>()

    suspend fun draw(mediaType: Int? = null): CardEntity? {
        val rarities = weights ?: dao.rarities().also { weights = it }
        val candidates = rarities.filter { ids(it.id, mediaType).isNotEmpty() }
        if (candidates.isEmpty()) return null

        var roll = random.nextDouble() * candidates.sumOf { it.dropWeight }
        val rarity = candidates.firstOrNull { roll -= it.dropWeight; roll < 0 } ?: candidates.last()
        return dao.byId(ids(rarity.id, mediaType).random(random))
    }

    suspend fun drawPack(size: Int, mediaType: Int? = null): List<CardEntity> =
        List(size) { draw(mediaType) }.filterNotNull()

    private suspend fun ids(rarityId: Int, mediaType: Int?): List<Int> {
        val key = rarityId * 10 + (mediaType ?: 9)
        return idsByRarity.getOrPut(key) {
            if (mediaType == null) dao.idsByRarity(rarityId) else dao.idsByRarityAndType(rarityId, mediaType)
        }
    }
}
