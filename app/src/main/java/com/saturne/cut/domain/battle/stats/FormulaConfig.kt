package com.saturne.cut.domain.battle.stats

/**
 * Paramètres de la formule de stats. CineClap/03-stats/calcul-stats.md.
 * Les défauts sont la « variante prudente » figée sur ordre de l'utilisateur ([PROVISOIRE]) : elle s'écarte de la bible
 * sur [efficiency] (0,6 [VALIDÉ] dans la bible), [costValueScale] (coûts 1 et 5) et [actorMultiplier].
 * Les listes indexées par coût ont l'index 0 inutilisé, pour que `liste[coût]` se lise directement.
 */
data class FormulaConfig(
    /** Échelle de la valeur d'une carte (valeur = échelle x coût x variation). 15 au lieu de 10 : plus de résolution sur les petits coûts, donc moins de cartes identiques. */
    val statScale: Double = 15.0,
    /** Part des dégâts réellement infligés par point d'ATK (0,6 dans la bible, 1,2 ici : moins d'ATK, plus de PV). */
    val efficiency: Double = 1.2,
    /** Variation de +-15 % de la valeur selon la position dans la bande de notoriété. */
    val variation: Double = 0.15,
    /** Bornes de notoriété des coûts 1 à 5 (section 1). */
    val bandBounds: List<Double> = listOf(0.0, 28.75, 72.5, 92.5, 98.75, 100.0),
    /** Combats subis P selon le coût (section 2). */
    val combatsByCost: List<Int> = listOf(0, 4, 4, 4, 3, 2),
    /** Pente, plancher et plafond de la part d'ATK (section 3). Plafond 0,65 (0,8 dans la bible) : plus de canons de verre extrêmes. */
    val shareSlope: Double = 0.3,
    val shareMin: Double = 0.2,
    val shareMax: Double = 0.65,
    /** Moyenne bayésienne de la note : poids de la moyenne globale et valeur de celle-ci. */
    val bayesWeight: Double = 500.0,
    val bayesMean: Double = 6.5,
    /** Bonus de base des acteurs (ATK) et des réalisateurs (PV) par coût 1 à 5, à partir de l'index 1. */
    val actorBonusByCost: List<Int> = listOf(0, 1, 2, 2, 3, 4),
    val directorBonusByCost: List<Int> = listOf(0, 2, 3, 4, 6, 8),
    /** Multiplicateur des bonus d'acteur (1,0 dans la bible). */
    val actorMultiplier: Double = 1.5,
    /** Multiplicateur de valeur par coût : coût 1 x1,3 et coût 5 x0,85 (1,0 dans la bible). */
    val costValueScale: List<Double> = listOf(1.0, 1.3, 1.0, 1.0, 1.0, 0.85),
) {
    val maxCost: Int get() = bandBounds.size - 1
}
