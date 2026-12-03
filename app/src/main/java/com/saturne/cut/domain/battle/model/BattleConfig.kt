package com.saturne.cut.domain.battle.model

/** Valeurs chiffrées des salles. CineClap/02-regles/salles.md [PROVISOIRE]. */
data class RoomValues(
    val imaxAtkBonus: Int = 1,
    /** Rushes : cartes montrées, dont une seule rejoint la main. */
    val rushesCards: Int = 2,
    /** Cinéma Ambulant : tour pendant lequel les cartes d'ici peuvent être déplacées. */
    val travelingTurn: Int = 4,
    /** Remake : tour où les cartes reviennent, et part des PV de base rendue (1 sur ce nombre, arrondie au supérieur). */
    val remakeTurn: Int = 5,
    val remakePvDivisor: Int = 2,
    /** Convention : tour à l'ouverture duquel les personnes sont réunies. */
    val conventionTurn: Int = 6,
    val artHousePvBonus: Int = 2,
    val armoredMaxLossPerTurn: Int = 3,
    val openCastingMultiplierBonus: Int = 1,
    val bigScreenDamageFactor: Int = 2,
    val midnightCombatStartTurn: Int = 2,
    val matineeCombatStartTurn: Int = 4,
    val masterclassPvBonus: Int = 2,
    val redCarpetAtkBonus: Int = 1,
    val festivalFirstTurn: Int = 3,
    val retrospectiveSagaFactor: Int = 2,
    val marathonMinCards: Int = 2,
    val marathonAtkBonus: Int = 2,
    val eightiesFirstYear: Int = 1980,
    val eightiesLastYear: Int = 1989,
    val eightiesPvBonus: Int = 2,
    val eightiesAtkBonus: Int = 1,
    val classicBeforeYear: Int = 1980,
    val classicPvBonus: Int = 3,
    val newReleasesFirstYear: Int = 2020,
    val newReleasesAtkBonus: Int = 2,
    val homagePvBonus: Int = 2,
    val videoStoreCards: Int = 1,
    val editingRoomCards: Int = 1,
    val recallCardsPerFlop: Int = 1,
    val vipEnergy: Int = 1,
    val popcornEnergy: Int = 1,
    val criticTurn: Int = 6,
    /** Part des PV restants perdue : 1 / diviseur, arrondie au supérieur. */
    val criticPvDivisor: Int = 2,
    val flopRoomTokensPerRoom: Int = 1,
    val exclusiveMaxForbiddenCost: Int = 1,
    val ticketCardsPerTurn: Int = 1,
    val ticketPvBonus: Int = 2,
    val premiereDiscount: Int = 1,
    val premiereMinCost: Int = 0,
    val freeScreeningTurn: Int = 6,
    val intimateSeats: Int = 2,
    val intimateAtkBonus: Int = 3,
    val lobbyExtraSeats: Int = 1,
)

/**
 * Bonus de saga. CineClap/02-regles/regles-combat.md section 5 : table x3 et portée « même salle » choisies par l'utilisateur le 2026-11-18
 * après simulation (la table x1 initiale ne donnait que +0,6 point pour une paire).
 * Une carte reçoit, par autre film de sa saga vivant dans la même salle et le même camp (au plus [maxPartners]),
 * [atkByCost] d'ATK et [pvByCost] de PV selon son coût. Additif, jamais multiplié. `maxPartners = 0` le désactive.
 * Les listes sont indexées par coût (index 0 inutilisé) ; un coût au-delà (mythique à 6) prend la dernière valeur.
 */
data class SagaValues(
    val atkByCost: List<Int> = listOf(0, 3, 3, 3, 6, 9),
    val pvByCost: List<Int> = listOf(0, 3, 6, 9, 9, 12),
    val maxPartners: Int = 2,
) {
    fun atkFor(cost: Int): Int = atkByCost[cost.coerceIn(1, atkByCost.lastIndex)]
    fun pvFor(cost: Int): Int = pvByCost[cost.coerceIn(1, pvByCost.lastIndex)]
}

/**
 * Paramètres de partie. Hypothèses v1 [PROVISOIRE] sauf mention (CineClap/02-regles/regles-combat.md section 4).
 * [energyByTurn] et [roomRevealTurns] sont indexés par tour - 1 / par salle.
 */
data class BattleConfig(
    val turns: Int = 6,
    val seatsPerSide: Int = 4,
    val roomCount: Int = 3,
    val startingHandSize: Int = 3,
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
    /** Outil de test : salle imposée par position (null ou absente : tirée au hasard). */
    val forcedRooms: List<RoomEffect?> = emptyList(),
    val sagaValues: SagaValues = SagaValues(),
) {
    fun energyAt(turn: Int): Int = energyByTurn[turn - 1]
    fun isLastTurn(turn: Int): Boolean = turn == turns

    /** Premier tour de combat d'une salle d'effet [effect]. */
    fun combatStartTurnFor(effect: RoomEffect): Int = when (effect) {
        RoomEffect.MIDNIGHT -> roomValues.midnightCombatStartTurn
        RoomEffect.MATINEE -> roomValues.matineeCombatStartTurn
        else -> combatStartTurn
    }
}
