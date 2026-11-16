package com.saturne.cut.domain.battle.sim

import com.saturne.cut.domain.battle.ai.BattleAi
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.battle.model.GameOutcome
import com.saturne.cut.domain.battle.model.Side

/**
 * Parties simulées. Concurrent 1 = (deckA, aiA), concurrent 2 = (deckB, aiB).
 * Avec [mirror], chaque graine est jouée deux fois, les camps étant échangés (le nombre de parties double).
 */
data class SimulationSpec(
    val games: Int,
    val baseSeed: Long,
    val deckA: List<CardDef>,
    val deckB: List<CardDef>,
    val aiA: BattleAi,
    val aiB: BattleAi,
    val config: BattleConfig,
    val mirror: Boolean = true,
)

/** Simulation mono-thread, déterministe : la partie i utilise la graine baseSeed + i. */
object BatchSimulator {
    fun run(spec: SimulationSpec): SimulationReport {
        val started = System.nanoTime()
        val collector = MetricsCollector(spec.config.combatStartTurn, spec.config.seatsPerSide)
        var wins1 = 0; var wins2 = 0; var draws = 0
        for (i in 0 until spec.games) {
            val seed = spec.baseSeed + i
            for (mirrored in if (spec.mirror) booleanArrayOf(false, true) else booleanArrayOf(false)) {
                val (da, db, aa, ab) = if (mirrored) Lineup(spec.deckB, spec.deckA, spec.aiB, spec.aiA)
                else Lineup(spec.deckA, spec.deckB, spec.aiA, spec.aiB)
                collector.beginGame(da, db)
                val end = GameRunner.play(da, db, aa, ab, spec.config, seed, collector)
                collector.endGame()
                when (val o = end.outcome) {
                    is GameOutcome.Win -> {
                        val contestant1 = (o.winner == Side.A) != mirrored
                        if (contestant1) wins1++ else wins2++
                    }
                    is GameOutcome.Draw -> draws++
                    null -> error("partie sans résultat (graine $seed)")
                }
            }
        }
        val report = SimulationReport(
            name1 = spec.aiA.javaClass.simpleName.ifEmpty { "IA" },
            name2 = spec.aiB.javaClass.simpleName.ifEmpty { "IA" },
            games = collector.games,
            wins1 = wins1, wins2 = wins2, draws = draws,
            roomsTotal = collector.roomsTotal, roomsTied = collector.roomsTied,
            gamesWithTiedRoom = collector.gamesWithTiedRoom,
            captureTotalPv = collector.captureTotalPv, captureBonusPv = collector.captureBonusPv,
            placedByCost = collector.placedByCost.toList(), flopsByCost = collector.flopsByCost.toList(),
            placedByProfile = collector.placedByProfile.toList(), flopsByProfile = collector.flopsByProfile.toList(),
            atkEngagedByProfile = collector.atkEngagedByProfile.toList(), pvLeftByProfile = collector.pvLeftByProfile.toList(),
            cardOverflows = collector.cardOverflows, roomOverflows = collector.roomOverflows,
            gamesWithCardOverflow = collector.gamesWithCardOverflow, gamesWithRoomOverflow = collector.gamesWithRoomOverflow,
            gamesWithFlop = collector.gamesWithFlop, firstFlopTurnSum = collector.firstFlopTurnSum,
            turnsPlayed = collector.turnsPlayed,
        )
        report.elapsedMs = (System.nanoTime() - started) / 1_000_000
        return report
    }

    private data class Lineup(val da: List<CardDef>, val db: List<CardDef>, val aa: BattleAi, val ab: BattleAi)
}
