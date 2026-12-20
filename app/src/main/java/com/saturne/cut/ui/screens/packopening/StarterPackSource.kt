package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.StarterPackDraw
import com.saturne.cut.domain.gacha.StarterSlot
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity

/** Tirages d'un pack de départ au plus, tant qu'il contient une carte déjà possédée (pack de départ précédent). */
private const val STARTER_DRAW_ATTEMPTS = 3

/** Packs de bienvenue du premier lancement, tirés selon leur recette (voir `StarterPacks`). */
internal class StarterPackSource(
    private val localRepository: LocalCardRepository,
    private val collectionRepository: CollectionRepository,
    private val starterDraw: StarterPackDraw,
) {
    /** Pack de départ : cartes tirées selon [recipe], rangées par rareté croissante comme un pack ordinaire ; la pity n'avance pas. */
    suspend fun pack(recipe: List<StarterSlot>, state: PlayerGachaState, idPoolByRarity: Map<CardRarity, List<Int>>): BoosterPackResult {
        val cards = localRepository.getCardsBySqlIds(drawStarterIds(recipe, idPoolByRarity)).sortedBy { it.rarity }
        return BoosterPackResult(
            cards = cards,
            packGlowRarity = cards.maxOfOrNull { it.rarity } ?: CardRarity.COMMON,
            isGodPack = false,
            updatedState = state,
        )
    }

    /** Pack de départ prêt à montrer, avec ses cartes nouvelles (un pack de départ ne rapporte jamais de billets). */
    suspend fun drawn(recipe: List<StarterSlot>, state: PlayerGachaState, idPoolByRarity: Map<CardRarity, List<Int>>): DrawnPack {
        val pack = pack(recipe, state, idPoolByRarity)
        return DrawnPack(pack, state, collectionRepository.packOwnership(pack, isStarter = true))
    }

    /**
     * Cartes d'un pack de départ. Une carte déjà possédée (tirée par un pack de départ précédent) est écartée et le pack
     * retiré : les trois packs réunis doivent garder des cartes distinctes pour suffire au premier deck.
     */
    private suspend fun drawStarterIds(recipe: List<StarterSlot>, idPoolByRarity: Map<CardRarity, List<Int>>): List<Int> {
        // Cases et leurs versions sans plafond de coût (repli de StarterPackDraw), lues une fois avant le tirage
        val slots = (recipe + recipe.filter { it.maxCost != null }.map { it.copy(maxCost = null) }).distinct()
        val candidates = slots.associateWith { localRepository.starterCandidates(it) }
        var excluded = emptySet<Int>()
        var ids = emptyList<Int>()
        repeat(STARTER_DRAW_ATTEMPTS) {
            ids = starterDraw.draw(recipe, { candidates[it].orEmpty() }, idPoolByRarity, excluded)
            val owned = collectionRepository.getOwnedForIds(ids.map(Int::toString)).keys.mapNotNull(String::toIntOrNull)
            if (owned.isEmpty()) return ids
            excluded = excluded + owned
        }
        return ids
    }
}
