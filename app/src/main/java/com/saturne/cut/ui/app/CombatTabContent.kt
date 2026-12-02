package com.saturne.cut.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.ui.screens.battle.BattleScreen
import com.saturne.cut.ui.screens.battle.BattleTestViewModel
import com.saturne.cut.ui.screens.battle.CombatMenuScreen
import com.saturne.cut.ui.screens.battle.DeckPickerDialog

/**
 * Onglet Combat : bloc déplacé tel quel depuis MainActivity (le combat est gelé, ses arguments ne changent pas).
 * @param inBattle partie en cours (true) ou menu (false)
 * @param battleDebugTools outils de debug du combat, selon [com.saturne.cut.domain.account.Access.battleDebugTools]
 */
@Composable
fun CombatTabContent(
    inBattle: Boolean,
    onInBattleChange: (Boolean) -> Unit,
    battleDebugTools: Boolean,
) {
    // Le même ViewModel sert au menu (choix du deck) et à la partie : le deck choisi y reste
    val battleViewModel: BattleTestViewModel = viewModel()
    var deckPickerOpen by rememberSaveable { mutableStateOf(false) }
    if (inBattle) {
        BattleScreen(
            onExit = { onInBattleChange(false) },
            viewModel = battleViewModel,
            debugTools = battleDebugTools,
        )
    } else {
        val battleState by battleViewModel.uiState.collectAsState()
        CombatMenuScreen(
            onPlay = { onInBattleChange(true) },
            onDeck = { deckPickerOpen = true },
            deckName = battleState.playerName,
        )
        if (deckPickerOpen) {
            DeckPickerDialog(
                decks = battleState.decks,
                selectedId = battleState.playerDeckId,
                onSelect = battleViewModel::onSelectPlayerDeck,
                onClose = { deckPickerOpen = false },
            )
        }
    }
}
