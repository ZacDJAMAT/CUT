package com.saturne.cut.domain.battle.model

/** Valeurs chiffrées des salles. CineClap/02-regles/salles.md [PROVISOIRE]. */
data class RoomValues(
    val imaxAtkBonus: Int = 1,
    val artHousePvBonus: Int = 2,
    val armoredMaxLossPerTurn: Int = 3,
    val openCastingMultiplierBonus: Int = 1,
)

/**
 * Paramètres de partie. Hypothèses v1 [PROVISOIRE] sauf mention (CineClap/02-regles/regles-combat.md section 4).
 * [energyByTurn] et [roomRevealTurns] sont indexés par tour - 1 / par salle.
 */
data class BattleConfig(
    val turns: Int = 6,
    val seatsPerSide: Int = 4,
    val roomCount: Int = 3,
    val startingHandSize: Int = 3,
    val maxHandSize: Int = 7,
    val energyByTurn: IntArray = intArrayOf(1, 2, 3, 4, 5, 6),
    /** Tour de révélation de la salle i (Snap : 1, 2, 3). */
    val roomRevealTurns: IntArray = intArrayOf(1, 2, 3),
    /** Acte I = tours avant celui-ci (sans combat). */
    val combatStartTurn: Int = 3,
    /** Multiplicateur maximal des personnes (regles-combat.md section 5, VALIDÉ). */
    val maxPersonMultiplier: Int = 3,
    /** Effets tirables pour les salles. {NEUTRAL} : 3 salles neutres. */
    val enabledRoomEffects: Set<RoomEffect> = setOf(RoomEffect.NEUTRAL),
    val roomValues: RoomValues = RoomValues(),
) {
    fun energyAt(turn: Int): Int = energyByTurn[turn - 1]
    fun isLastTurn(turn: Int): Boolean = turn == turns
}
