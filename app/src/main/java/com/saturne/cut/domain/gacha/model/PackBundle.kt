package com.saturne.cut.domain.gacha.model

import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.domain.model.CutCardModel

/**
 * Packs ouverts ensemble (« Ouverture ×N »), dans l'ordre du tirage : chaque pack part de l'état laissé par le
 * précédent. La révélation et le bilan les montrent comme un seul pack ([asRevealPack]).
 */
data class PackBundle(val packs: List<BoosterPackResult>) {
    init {
        require(packs.isNotEmpty()) { "Un groupe contient au moins un pack" }
    }

    /** Toutes les cartes, par rareté croissante : la meilleure est révélée en dernier. Tri stable, ordre des packs gardé à rareté égale. */
    val cards: List<CutCardModel> = packs.flatMap { it.cards }.sortedBy { it.rarity }

    /** Une seule lumière à l'ouverture : celle de la meilleure carte de tous les packs. */
    val glowRarity: CardRarity = packs.maxOf { it.packGlowRarity }

    /** État du joueur après le dernier pack : packs ouverts et possession de tout le groupe. */
    val finalState: PlayerGachaState = packs.last().updatedState

    /** Le groupe vu comme un seul pack ; un groupe d'un pack est ce pack, inchangé. */
    fun asRevealPack(): BoosterPackResult = packs.singleOrNull() ?: BoosterPackResult(
        cards = cards,
        packGlowRarity = glowRarity,
        isGodPack = packs.all { it.isGodPack },
        updatedState = finalState,
    )
}
