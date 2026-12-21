package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity

/**
 * Taux et garanties d'un booster, lus dans les mêmes [PackRules] que celles données au moteur ([BoosterGachaEngine]) :
 * les taux affichés sont les taux tirés, jamais recopiés. C'est ce que la boutique montre au joueur.
 */
class PackOdds(private val rules: PackRules) {

    /** Rareté minimale présente dans chaque pack. */
    val guaranteedRarity: CardRarity get() = rules.guaranteed

    /** Chance de chaque rareté pour une carte d'un pack normal, en pourcentage (avant la garantie), 0 % compris. */
    fun cardChancesPercent(): Map<CardRarity, Float> = rules.cardTable.chancesPercent()

    /** Rareté la plus basse d'un god pack : toutes ses cartes la valent ou mieux. */
    val godPackMinRarity: CardRarity get() = rules.godTable.chancesPercent().filterValues { it > 0f }.keys.min()

    /** Chance de chaque rareté pour une carte d'un god pack, en pourcentage, à partir de [godPackMinRarity]. */
    fun godPackCardChancesPercent(): Map<CardRarity, Float> =
        rules.godTable.chancesPercent().filterKeys { it >= godPackMinRarity }

    companion object {
        /** Cartes par pack. */
        const val CARDS_PER_PACK = BoosterGachaEngine.CARDS_PER_PACK

        /** Chance qu'un pack soit un god pack, en pourcentage. */
        const val GOD_PACK_CHANCE_PERCENT = BoosterGachaEngine.GOD_PACK_CHANCE * PERCENT
    }
}

private const val PERCENT = 100f
