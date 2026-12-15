package com.saturne.cut.domain.battle.ai

import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.deck.OpponentDeckSetting
import kotlin.random.Random

/** D'où vient le deck d'un adversaire ; la base de cartes est derrière, côté données. */
fun interface OpponentDeckSource {
    /**
     * Un deck neuf à la hauteur de [playerDeck] (note de deck), décalée selon [setting] ; null s'il ne peut pas être composé.
     * [level] ne sert qu'à nommer l'adversaire.
     */
    suspend fun draw(level: DifficultyLevel, playerDeck: List<CardDef>, setting: OpponentDeckSetting, random: Random): NamedDeck?
}
