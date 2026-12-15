package com.saturne.cut.ui.screens.battle

import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.battle.ai.OpponentDeckSource
import com.saturne.cut.domain.battle.catalog.NamedDeck
import com.saturne.cut.domain.battle.model.CardDef
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.domain.battle.catalog.RealBattleConfig
import com.saturne.cut.domain.battle.catalog.RealDecks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Partie contre un niveau choisi (CineClap/05-architecture/plan-ia.md, lot 5). */
class DifficultyMatchTest {
    /** Source factice : un deck numéroté à chaque tirage. */
    private class Source(private val failing: Boolean = false) : OpponentDeckSource {
        var draws = 0
        val levels = ArrayList<DifficultyLevel>()
        val settings = ArrayList<OpponentDeckSetting>()
        override suspend fun draw(level: DifficultyLevel, playerDeck: List<CardDef>, setting: OpponentDeckSetting, random: kotlin.random.Random): NamedDeck? {
            if (failing) error("catalogue illisible")
            levels += level
            settings += setting
            return NamedDeck("ai-level-${level.number}", "Tirage ${++draws}", tier = 0, cards = RealDecks.all.last().cards)
        }
    }

    private fun viewModel(source: OpponentDeckSource) =
        BattleViewModel(RealBattleConfig.WITH_ROOMS, RealDecks.all, Dispatchers.Unconfined, Dispatchers.Unconfined, thinkingScale = 0.0).apply { setOpponentSource(source) }

    @Test fun prepareMatch_playsAgainstTheDrawnDeck() = runBlocking {
        val source = Source()
        val vm = viewModel(source)
        assertTrue(vm.prepareMatch(DifficultyLevel.FIVE))
        assertEquals("Tirage 1", vm.uiState.value.opponentName)
        assertEquals(listOf(DifficultyLevel.FIVE), source.levels)
    }

    /** Le réglage choisi accompagne le premier tirage et chaque nouvelle partie. */
    @Test fun deckSetting_followsEveryDraw() = runBlocking {
        val source = Source()
        val vm = viewModel(source)
        vm.prepareMatch(DifficultyLevel.FOUR, OpponentDeckSetting.STRONG)
        vm.onNewGame()
        assertEquals(listOf(OpponentDeckSetting.STRONG, OpponentDeckSetting.STRONG), source.settings)
    }

    @Test fun replayKeepsTheDeck_newGameDrawsAnother() = runBlocking {
        val vm = viewModel(Source())
        vm.prepareMatch(DifficultyLevel.TWO)
        val seed = vm.uiState.value.seed
        vm.onReplaySameSeed()
        assertEquals("Tirage 1", vm.uiState.value.opponentName)
        assertEquals(seed, vm.uiState.value.seed)
        vm.onNewGame()
        assertEquals("Tirage 2", vm.uiState.value.opponentName)
    }

    /** Un changement de decks du joueur pendant la partie ne remplace pas l'adversaire du niveau. */
    @Test fun playerDecksChange_keepsTheLevelOpponent() = runBlocking {
        val vm = viewModel(Source())
        vm.prepareMatch(DifficultyLevel.THREE)
        val mine = NamedDeck("player-1", "Deck 1", tier = 0, cards = RealDecks.all.first().cards)
        vm.setPlayerDecks(listOf(mine), "player-1")
        assertEquals("player-1", vm.uiState.value.playerDeckId)
        assertEquals("Tirage 1", vm.uiState.value.opponentName)
    }

    @Test fun leavingTheBattle_forgetsTheLevel() = runBlocking {
        val source = Source()
        val vm = viewModel(source)
        vm.prepareMatch(DifficultyLevel.FOUR)
        vm.onLeaveBattle()
        assertNotEquals("Tirage 1", vm.uiState.value.opponentName)
        assertEquals(1, source.draws)
    }

    @Test fun failedDraw_leavesTheGameUntouched() = runBlocking {
        val vm = viewModel(Source(failing = true))
        val before = vm.uiState.value.opponentName
        assertFalse(vm.prepareMatch(DifficultyLevel.ONE))
        assertEquals(before, vm.uiState.value.opponentName)
    }

    @Test fun level_isClampedToTheKnownLevels() {
        assertEquals(DifficultyLevel.ONE, DifficultyLevel.of(0))
        assertEquals(DifficultyLevel.FIVE, DifficultyLevel.of(9))
    }
}
