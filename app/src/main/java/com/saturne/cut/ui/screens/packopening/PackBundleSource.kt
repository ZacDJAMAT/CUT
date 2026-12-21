package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.PackRules
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.gacha.drawBundle
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.model.CardRarity

/** Groupe tiré, pas encore coupé : rien n'est écrit tant que le sachet n'est pas coupé. */
internal class PreparedBundle(val size: Int, val revealPack: BoosterPackResult, val ownership: PackOwnership)

/** Packs supplémentaires de « Ouverture ×N », tirés à la suite du sachet déjà préparé (voir `drawBundle`). */
internal class PackBundleSource(
    private val engine: BoosterGachaEngine,
    private val localRepository: LocalCardRepository,
    private val collectionRepository: CollectionRepository,
) {
    /** [first] et `size - 1` packs de plus, fusionnés pour la révélation ; nouveautés et doublons sur toutes les cartes. */
    suspend fun bundle(
        first: BoosterPackResult,
        size: Int,
        idPoolByRarity: Map<CardRarity, List<Int>>,
        tier: PackTier = PackTier.STANDARD,
    ): PreparedBundle {
        val rules = PackRules.forPool(tier, idPoolByRarity)
        val bundle = drawBundle(engine, first, size - 1, idPoolByRarity, rules, localRepository::getCardsBySqlIds)
        val reveal = bundle.asRevealPack()
        return PreparedBundle(bundle.packs.size, reveal, collectionRepository.packOwnership(reveal, isStarter = false))
    }
}
