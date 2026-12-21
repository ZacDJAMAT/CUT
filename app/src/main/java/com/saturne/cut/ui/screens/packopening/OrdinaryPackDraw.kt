package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.PackRules
import com.saturne.cut.domain.gacha.PackTier
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity

/**
 * Pack ordinaire tiré en mémoire, rien n'est encore écrit. Un lot acheté en boutique en réunit plusieurs : [pack] est le
 * premier, [revealPack] toutes les cartes du lot fusionnées (le pack lui-même quand il est seul).
 *
 * @property drawnFrom état dont le tirage est parti : si celle de l'appareil a changé depuis, le pack est périmé
 * @property ownership nouveautés et doublons de toutes les cartes du lot
 * @property billetsBefore solde de billets juste avant le crédit des doublons (renseigné quand le pack est écrit)
 * @property packCount packs du lot
 * @property tier niveau du pack : la boutique en colore le sachet
 */
internal class DrawnPack(
    val pack: BoosterPackResult,
    val drawnFrom: PlayerGachaState,
    val ownership: PackOwnership,
    val billetsBefore: Int = 0,
    val revealPack: BoosterPackResult = pack,
    val packCount: Int = 1,
    val tier: PackTier = PackTier.STANDARD,
) {
    fun withBilletsBefore(billets: Int) = DrawnPack(pack, drawnFrom, ownership, billets, revealPack, packCount, tier)
}

/** Tirage d'un pack ordinaire, commun à l'onglet Boosters et à la boutique : anti-doublon sur la collection. */
internal class OrdinaryPackDraw(
    private val localRepository: LocalCardRepository,
    private val collectionRepository: CollectionRepository,
    private val gachaPrefs: GachaStatePrefs,
    private val engine: BoosterGachaEngine = BoosterGachaEngine(),
) {
    private val bundles = PackBundleSource(engine, localRepository, collectionRepository)

    /**
     * [count] packs de niveau [tier] tirés l'un après l'autre dans [idPoolByRarity] (catalogue complet ou pool d'un type de
     * pack) : une carte ne sort qu'une fois dans le lot, et doublons et nouveautés se comptent sur tout le lot.
     */
    suspend fun draw(
        owner: String,
        idPoolByRarity: Map<CardRarity, List<Int>>,
        tier: PackTier = PackTier.STANDARD,
        count: Int = 1,
    ): DrawnPack {
        val gachaState = gachaPrefs.load(owner)
        val first = engine.openBoosterFromSqlPool(
            state = gachaState.copy(ownedCardIds = collectionRepository.ownedSqlIds()),
            idPoolByRarity = idPoolByRarity,
            rules = PackRules.forPool(tier, idPoolByRarity),
            hydrateCards = localRepository::getCardsBySqlIds,
        )
        val lot = bundles.bundle(first, count, idPoolByRarity, tier)
        return DrawnPack(first, gachaState, lot.ownership, revealPack = lot.revealPack, packCount = lot.size, tier = tier)
    }
}
