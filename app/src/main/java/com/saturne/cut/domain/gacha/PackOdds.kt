package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity

/**
 * Taux et garanties d'un booster, tels que le moteur ([BoosterGachaEngine]) les applique : lus dans [RarityTable],
 * [PityRules] et le moteur, jamais recopiés. C'est ce que la boutique montre au joueur.
 */
object PackOdds {
    /** Cartes par pack. */
    const val CARDS_PER_PACK = BoosterGachaEngine.CARDS_PER_PACK

    /** Rareté minimale présente dans chaque pack. */
    val guaranteedRarity: CardRarity get() = BoosterGachaEngine.GUARANTEED_RARITY

    /** Chance de chaque rareté pour une carte d'un pack normal, en pourcentage (avant les garanties). */
    fun cardChancesPercent(): Map<CardRarity, Float> = RarityTable.STANDARD.chancesPercent()

    /** Chance qu'un pack soit un god pack, en pourcentage. */
    const val GOD_PACK_CHANCE_PERCENT = BoosterGachaEngine.GOD_PACK_CHANCE * PERCENT

    /** Chance de chaque rareté pour une carte d'un god pack, en pourcentage. */
    fun godPackCardChancesPercent(): Map<CardRarity, Float> = RarityTable.GOD_PACK.chancesPercent()

    /** Rareté la plus basse d'un god pack : toutes ses cartes la valent ou mieux. */
    val godPackMinRarity: CardRarity get() = RarityTable.GOD_PACK.chancesPercent().keys.min()

    /** Packs d'affilée sans Épique ou mieux au bout desquels le pack suivant en contient une. */
    const val EPIC_PITY_PACKS = PityRules.EPIC_THRESHOLD
}

private const val PERCENT = 100f
