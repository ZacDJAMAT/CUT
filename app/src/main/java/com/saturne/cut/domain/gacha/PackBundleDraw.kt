package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.gacha.model.BoosterPackResult
import com.saturne.cut.domain.gacha.model.PackBundle
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

/**
 * Complète le pack déjà tiré [first] de [extra] packs, comme autant d'ouvertures successives : chaque pack part de
 * l'état laissé par le précédent (anti-doublon enchaîné), avec les mêmes [rules]. Une carte ne sort qu'une fois dans le groupe : les
 * identifiants déjà tirés sont exclus des packs suivants.
 */
suspend fun drawBundle(
    engine: BoosterGachaEngine,
    first: BoosterPackResult,
    extra: Int,
    pool: Map<CardRarity, List<Int>>,
    rules: PackRules,
    hydrate: suspend (List<Int>) -> List<CutCardModel>,
): PackBundle {
    require(extra >= 0) { "Nombre de packs supplémentaires négatif : $extra" }
    val packs = mutableListOf(first)
    val drawnIds = first.cards.sqlIds().toMutableSet()
    repeat(extra) {
        val pack = engine.openBoosterFromSqlPool(packs.last().updatedState, pool, rules, drawnIds.toSet(), hydrate)
        drawnIds += pack.cards.sqlIds()
        packs += pack
    }
    return PackBundle(packs)
}

/** Identifiants SQL des cartes : l'id d'une carte du catalogue est son identifiant SQL en texte. */
private fun List<CutCardModel>.sqlIds(): List<Int> = mapNotNull { it.id.toIntOrNull() }
