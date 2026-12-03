package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.fixtures.NamedDeck
import kotlin.random.Random

/** D'où vient le deck d'un adversaire de niveau donné ; la base de cartes est derrière, côté données. */
fun interface OpponentDeckSource {
    /** Un deck neuf du niveau, ou null s'il ne peut pas être composé. */
    suspend fun draw(level: DifficultyLevel, random: Random): NamedDeck?
}
