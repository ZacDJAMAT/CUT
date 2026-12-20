package com.saturne.cut.domain.battle.stats

/**
 * Paramètres de la formule de stats. CineClap/03-stats/calcul-stats.md.
 * Les défauts sont le réglage issu de la simulation d'équilibrage du 2026-11-18 (calcul-stats.md v0.4, [PROVISOIRE]) :
 * tank et canon de verre à égalité, deck du haut de bande sous 70 % contre le bas de bande (65 % avant la v0.5), acteurs et réalisateurs à égalité.
 * Source unique de la formule : les outils d'équilibrage et le générateur de stats l'utilisent directement.
 * Les listes indexées par coût ont l'index 0 inutilisé, pour que `liste[coût]` se lise directement.
 */
data class FormulaConfig(
    /** Échelle de la valeur d'une carte (valeur = échelle x coût x variation). 15 au lieu de 10 : plus de résolution sur les petits coûts, donc moins de cartes identiques. */
    val statScale: Double = 15.0,
    /** Part des dégâts réellement infligés par point d'ATK. 0,4 : un point d'ATK coûte moins de valeur, ce qui équilibre tanks et canons de verre (1,2 avant le 2026-11-18). */
    val efficiency: Double = 0.4,
    /** Variation de +-6 % de la valeur selon la position dans la bande de notoriété (15 % avant le 2026-11-18). */
    val variation: Double = 0.06,
    /** Variation des bonus de personne selon la position dans la bande (+-20 % : à 6 % les acteurs d'un même coût sortaient tous identiques). */
    val personVariation: Double = 0.20,
    /** Bornes de notoriété des coûts 1 à 5 (section 1). */
    val bandBounds: List<Double> = listOf(0.0, 28.75, 72.5, 92.5, 98.75, 100.0),
    /** Combats subis P selon le coût (section 2). */
    val combatsByCost: List<Int> = listOf(0, 4, 4, 4, 3, 2),
    /** Pente, plancher et plafond de la part d'ATK (section 3). Plafond 0,65 (0,8 à l'origine) : plus de canons de verre extrêmes. */
    val shareSlope: Double = 0.3,
    val shareMin: Double = 0.2,
    val shareMax: Double = 0.65,
    /** Moyenne bayésienne de la note : poids de la moyenne globale et valeur de celle-ci. */
    val bayesWeight: Double = 500.0,
    val bayesMean: Double = 6.5,
    /** Bonus de base des acteurs (ATK) et des réalisateurs (PV) par coût 1 à 5, à partir de l'index 1. */
    val actorBonusByCost: List<Int> = listOf(0, 1, 2, 2, 3, 4),
    val directorBonusByCost: List<Int> = listOf(0, 2, 3, 4, 6, 8),
    /** Multiplicateur des bonus d'acteur (1,0 à l'origine, 1,5 avant le 2026-11-18). */
    val actorMultiplier: Double = 2.0,
    /** Multiplicateur des bonus de réalisateur (1,0 avant le 2026-11-18). */
    val directorMultiplier: Double = 1.25,
    /** Multiplicateur de valeur par coût : coût 1 x1,3 et coût 5 x0,85 (1,0 à l'origine). */
    val costValueScale: List<Double> = listOf(1.0, 1.3, 1.0, 1.0, 1.0, 0.85),
    /** Version écrite en base avec les stats (`stats_version`) : à incrémenter à chaque changement de formule ou de réglage. 2 : stats des mythiques (2026-11-18). 4 : Psychose, Parasite et Boyhood moins chères (2026-12-19). */
    val statsVersion: Int = 4,
    /**
     * Surcoût d'une mythique : elle coûte le coût de son équivalent non mythique + 1 (décision du 2026-11-18, calcul-stats.md section 6),
     * mais garde les stats de cet équivalent ; sa capacité paiera le +1 (pas encore implémentée).
     */
    val mythicCostBonus: Int = 1,
    /**
     * Mythiques dont le pouvoir ne vaut que s'il dure plusieurs tours : coût et stats imposés, à la place de ceux de la
     * formule (décision du 2026-12-19). Clé : id de la carte en base.
     */
    val mythicOverrides: Map<Int, MythicOverride> = mapOf(
        20402 to MythicOverride(cost = 4, atk = 4, pv = 22), // Psychose
        20404 to MythicOverride(cost = 4, atk = 16, pv = 10), // Parasite
        20416 to MythicOverride(cost = 2, atk = 6, pv = 10), // Boyhood
    ),
) {
    val maxCost: Int get() = bandBounds.size - 1
}

/** Coût et stats imposés d'une mythique. */
data class MythicOverride(val cost: Int, val atk: Int, val pv: Int)
