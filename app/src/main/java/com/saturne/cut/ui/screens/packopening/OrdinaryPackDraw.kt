package com.saturne.cut.ui.screens.packopening

import com.saturne.cut.data.local.GachaStatePrefs
import com.saturne.cut.data.repository.CollectionRepository
import com.saturne.cut.data.repository.LocalCardRepository
import com.saturne.cut.domain.gacha.BoosterGachaEngine
import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PlayerGachaState
import com.saturne.cut.domain.model.CardRarity

/**
 * Pack ordinaire tiré en mémoire, rien n'est encore écrit.
 *
 * @property drawnFrom pity dont le tirage est parti : si celle de l'appareil a changé depuis, le pack est périmé
 * @property billetsBefore solde de billets juste avant le crédit des doublons (renseigné quand le pack est écrit)
 */
internal class DrawnPack(
    val pack: BoosterPackResult,
    val drawnFrom: PlayerGachaState,
    val ownership: PackOwnership,
    val billetsBefore: Int = 0,
) {
    fun withBilletsBefore(billets: Int) = DrawnPack(pack, drawnFrom, ownership, billets)
}

/** Tirage d'un pack ordinaire, commun à l'onglet Boosters et à la boutique : anti-doublon sur la collection, pity de l'appareil. */
internal class OrdinaryPackDraw(
    private val localRepository: LocalCardRepository,
    private val collectionRepository: CollectionRepository,
    private val gachaPrefs: GachaStatePrefs,
    private val engine: BoosterGachaEngine = BoosterGachaEngine(),
) {
    suspend fun draw(owner: String, idPoolByRarity: Map<CardRarity, List<Int>>): DrawnPack {
        val gachaState = gachaPrefs.load(owner)
        val pack = engine.openBoosterFromSqlPool(
            state = gachaState.copy(ownedCardIds = collectionRepository.ownedSqlIds()),
            idPoolByRarity = idPoolByRarity,
            hydrateCards = localRepository::getCardsBySqlIds,
        )
        return DrawnPack(pack, gachaState, collectionRepository.packOwnership(pack, isStarter = false))
    }
}
