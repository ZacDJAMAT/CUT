package com.saturne.cut.domain.battle.sim

import com.saturne.cut.domain.battle.fixtures.StatProfile
import java.util.Locale

/**
 * Résultat agrégé d'une simulation (immuable). Le concurrent 1 est (deckA, aiA) de la spec, le 2 est (deckB, aiB),
 * y compris dans la passe miroir. [elapsedMs] est hors égalité : il dépend de l'horloge.
 */
data class SimulationReport(
    val name1: String,
    val name2: String,
    val games: Int,
    val wins1: Int,
    val wins2: Int,
    val draws: Int,
    val roomsTotal: Int,
    val roomsTied: Int,
    val gamesWithTiedRoom: Int,
    val captureTotalPv: Long,
    val captureBonusPv: Long,
    val placedByCost: List<Int>,
    val flopsByCost: List<Int>,
    val placedByProfile: List<Int>,
    val flopsByProfile: List<Int>,
    val atkEngagedByProfile: List<Long>,
    val pvLeftByProfile: List<Long>,
    val cardOverflows: Int,
    val roomOverflows: Int,
    val gamesWithCardOverflow: Int,
    val gamesWithRoomOverflow: Int,
    val gamesWithFlop: Int,
    val firstFlopTurnSum: Long,
    val turnsPlayed: Long,
) {
    var elapsedMs: Long = 0L
        internal set

    val winRate1 get() = ratio(wins1, games)
    val winRate2 get() = ratio(wins2, games)
    val drawRate get() = ratio(draws, games)
    val roomTieRate get() = ratio(roomsTied, roomsTotal)
    val gameWithTiedRoomRate get() = ratio(gamesWithTiedRoom, games)
    val personPvShare get() = if (captureTotalPv == 0L) 0.0 else captureBonusPv.toDouble() / captureTotalPv
    fun flopRateAtCost(cost: Int) = ratio(flopsByCost[cost], placedByCost[cost])
    fun flopRate(p: StatProfile) = ratio(flopsByProfile[p.ordinal], placedByProfile[p.ordinal])
    fun atkEngagedPerCard(p: StatProfile) = perPlaced(atkEngagedByProfile[p.ordinal], placedByProfile[p.ordinal])
    fun pvLeftPerCard(p: StatProfile) = perPlaced(pvLeftByProfile[p.ordinal], placedByProfile[p.ordinal])
    val gamesWithCardOverflowRate get() = ratio(gamesWithCardOverflow, games)
    val gamesWithRoomOverflowRate get() = ratio(gamesWithRoomOverflow, games)

    /** Tous les taux du rapport, pour les contrôles de bornes. */
    fun rates(): List<Double> =
        listOf(winRate1, winRate2, drawRate, roomTieRate, gameWithTiedRoomRate, personPvShare,
            gamesWithCardOverflowRate, gamesWithRoomOverflowRate) +
            placedByCost.indices.map { flopRateAtCost(it) } + StatProfile.entries.map { flopRate(it) }

    fun format(): String = buildString {
        fun pct(x: Double) = String.format(Locale.ROOT, "%.1f%%", x * 100)
        fun num(x: Double) = String.format(Locale.ROOT, "%.2f", x)
        appendLine("Parties : $games ($name1 contre $name2), durée de calcul ${elapsedMs} ms")
        appendLine("Victoires : ${pct(winRate1)} / ${pct(winRate2)}, égalités ${pct(drawRate)}")
        appendLine("Écart de taux de victoire (1 - 2) : ${num((winRate1 - winRate2) * 100)} points")
        appendLine("Salles à égalité de PV : ${pct(roomTieRate)} des salles ; parties avec au moins une salle nulle : ${pct(gameWithTiedRoomRate)}")
        appendLine("Part des PV de capture venant des réalisateurs : ${pct(personPvShare)}")
        appendLine("Taux de flop par coût (films posés) :")
        for (c in 1 until placedByCost.size) if (placedByCost[c] > 0) {
            appendLine("  coût $c : ${pct(flopRateAtCost(c))} sur ${placedByCost[c]} cartes")
        }
        appendLine("Tank / équilibré / canon de verre :")
        for (p in StatProfile.entries) {
            appendLine("  ${p.name} : flop ${pct(flopRate(p))}, ATK engagée ${num(atkEngagedPerCard(p))} par carte, PV restants ${num(pvLeftPerCard(p))} par carte")
        }
        appendLine("Dépassements de 99 : carte (ATK ou PV) ${cardOverflows} fois dans ${pct(gamesWithCardOverflowRate)} des parties ; total de salle ${roomOverflows} fois dans ${pct(gamesWithRoomOverflowRate)} des parties")
        appendLine("Durée : ${num(ratio(turnsPlayed, games.toLong()))} tours par partie (fixe), premier flop au tour ${num(if (gamesWithFlop == 0) 0.0 else firstFlopTurnSum.toDouble() / gamesWithFlop)} en moyenne (${pct(ratio(gamesWithFlop, games))} des parties ont un flop)")
    }

    private fun ratio(a: Int, b: Int) = if (b == 0) 0.0 else a.toDouble() / b
    private fun ratio(a: Long, b: Long) = if (b == 0L) 0.0 else a.toDouble() / b
    private fun perPlaced(total: Long, placed: Int) = if (placed == 0) 0.0 else total.toDouble() / placed
}
