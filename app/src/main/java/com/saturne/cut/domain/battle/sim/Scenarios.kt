package com.saturne.cut.domain.battle.sim

import com.saturne.cut.domain.battle.ai.GreedyAi
import com.saturne.cut.domain.battle.ai.RandomAi
import com.saturne.cut.domain.battle.fixtures.TestDecks
import com.saturne.cut.domain.battle.model.BattleConfig
import com.saturne.cut.domain.battle.model.RoomEffect

data class NamedScenario(val name: String, val spec: SimulationSpec)

/** Scénarios d'équilibrage de la v1 : trois confrontations, chacune en salles neutres puis avec salles activées. */
object Scenarios {
    private val neutral = BattleConfig()
    private val activated = BattleConfig(enabledRoomEffects = RoomEffect.entries.filter { it != RoomEffect.NEUTRAL }.toSet())

    fun all(gamesPerSide: Int, baseSeed: Long): List<NamedScenario> {
        val matchups = listOf(
            Triple("PALIER_1 vs FULL_CURVE, gloutonne/gloutonne", Pair(TestDecks.PALIER_1, TestDecks.FULL_CURVE), Pair(GreedyAi(), GreedyAi())),
            Triple("PALIER_1 vs PALIER_1, gloutonne/aléatoire", Pair(TestDecks.PALIER_1, TestDecks.PALIER_1), Pair(GreedyAi(), RandomAi)),
            Triple("PALIER_1 vs FULL_CURVE, aléatoire/aléatoire", Pair(TestDecks.PALIER_1, TestDecks.FULL_CURVE), Pair(RandomAi, RandomAi)),
        )
        return listOf("salles neutres" to neutral, "salles activées" to activated).flatMap { (label, cfg) ->
            matchups.map { (title, decks, ais) ->
                NamedScenario(
                    "$title, $label",
                    SimulationSpec(gamesPerSide, baseSeed, decks.first, decks.second, ais.first, ais.second, cfg, mirror = true),
                )
            }
        }
    }
}
