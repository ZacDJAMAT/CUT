package com.saturne.cut.domain.gacha

import com.saturne.cut.domain.model.CardRarity

/**
 * Règles effectives d'un pack pour un pool donné : ce que le moteur tire et ce que la boutique affiche ([PackOdds]).
 * Une rareté absente du pool n'est jamais demandée : sa part revient à la rareté présente juste en dessous, au lieu
 * d'un remplacement silencieux au moment du choix de la carte.
 */
class PackRules internal constructor(
    internal val cardTable: RarityTable,
    internal val godTable: RarityTable,
    /** Rareté minimale du pack, descendue à la rareté présente la plus proche si celle du niveau manque. */
    val guaranteed: CardRarity,
) {
    companion object {
        /** Règles du niveau [tier] pour [poolByRarity] (identifiants par rareté, celui que le moteur reçoit). */
        fun forPool(tier: PackTier, poolByRarity: Map<CardRarity, List<Int>>): PackRules =
            forRarities(tier, poolByRarity.filterValues { it.isNotEmpty() }.keys)

        /**
         * Règles du niveau [tier] quand seules les raretés [available] ont des cartes (pratique pour l'affichage, à
         * partir du compte du catalogue). Échoue sans Commune : aucune rareté ne pourrait reprendre les parts manquantes.
         */
        fun forRarities(tier: PackTier, available: Set<CardRarity>): PackRules {
            require(CardRarity.COMMON in available) { "Pool sans Commune : impossible de tirer un pack" }
            val missing = CardRarity.entries.toSet() - available
            return PackRules(
                cardTable = tier.table.without(missing),
                godTable = RarityTable.GOD_PACK.without(missing),
                guaranteed = available.filter { it <= tier.guaranteed }.max(),
            )
        }
    }
}
