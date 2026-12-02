package com.saturne.cut.ui.screens.cineclap

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.ui.components.battle.BattleBackdrop
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleSmoke
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.battle.BattleScreen
import com.saturne.cut.ui.screens.battle.BattleTestViewModel
import com.saturne.cut.ui.screens.battle.CombatMenuScreen
import com.saturne.cut.ui.screens.battle.DeckPickerDialog
import com.saturne.cut.ui.screens.deck.DeckScreen
import com.saturne.cut.ui.screens.deck.DeckViewModel
import kotlinx.coroutines.launch

private const val DECK_PAGE = 0
private const val BATTLE_PAGE = 1
private const val PAGE_COUNT = 2

/**
 * L'onglet CinéClap de l'app : deux pages côte à côte, le **Deck** et la **Bataille de salles**, qu'on atteint en glissant ou en
 * touchant la barre du jeu posée au-dessus de celle de l'app. Une partie prend tout l'écran : [onFullScreenChange] prévient l'app
 * de retirer sa barre de navigation (la barre du jeu disparaît aussi).
 *
 * Le deck affiché sur la page Deck est celui avec lequel on joue. Une version de développement ([debugTools]) peut jouer sans deck
 * complet, mais seulement avec un deck fourni choisi exprès dans « Decks de test » : jamais par défaut.
 */
@Composable
fun CineClapHub(debugTools: Boolean, onFullScreenChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    // Le même ViewModel sert au menu (choix du deck) et à la partie : le deck choisi y reste
    val battleViewModel: BattleTestViewModel = viewModel()
    val deckViewModel: DeckViewModel = viewModel()
    val playable by deckViewModel.playable.collectAsState()
    LaunchedEffect(playable) { playable?.let { battleViewModel.setPlayerDecks(it.decks, it.activeId) } }
    val battleState by battleViewModel.uiState.collectAsState()

    var inBattle by rememberSaveable { mutableStateOf(false) }
    var testPickerOpen by rememberSaveable { mutableStateOf(false) }
    // Deck de test choisi exprès par un développeur
    var pickedTestDeck by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(inBattle) { onFullScreenChange(inBattle) }
    DisposableEffect(Unit) { onDispose { onFullScreenChange(false) } }

    val activeDeck = playable?.active
    val canPlay = activeDeck?.ready == true || (debugTools && pickedTestDeck == battleState.playerDeckId)
    val pager = rememberPagerState(initialPage = BATTLE_PAGE) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val goTo: (Int) -> Unit = { page -> scope.launch { pager.animateScrollToPage(page) } }
    BackHandler(enabled = !inBattle && pager.currentPage == DECK_PAGE) { goTo(BATTLE_PAGE) }

    ProvideMotionEnabled(rememberSystemMotionEnabled()) {
        Box(modifier.fillMaxSize().background(BattleColors.Ink)) {
            if (inBattle) {
                BattleScreen(onExit = { inBattle = false }, viewModel = battleViewModel)
            } else {
                // Le décor est commun aux deux pages : il reste en place pendant qu'on glisse de l'une à l'autre
                BattleBackdrop(Modifier.fillMaxSize())
                BattleSmoke(Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize()) {
                    HorizontalPager(pager, Modifier.weight(1f), key = { it }) { page ->
                        when (page) {
                            DECK_PAGE -> DeckScreen(deckViewModel, onTestDecks = if (debugTools) ({ testPickerOpen = true }) else null)
                            else -> CombatMenuScreen(
                                deck = activeDeck, canPlay = canPlay, background = false,
                                onPlay = { inBattle = true },
                                onEditDeck = { goTo(DECK_PAGE) },
                            )
                        }
                    }
                    val tabs = cineClapTabs(deckAlert = activeDeck != null && !activeDeck.ready)
                    CineClapNavBar(tabs, position = { pager.currentPage + pager.currentPageOffsetFraction }, onSelect = goTo)
                }
                if (testPickerOpen) {
                    DeckPickerDialog(
                        decks = battleState.decks,
                        selectedId = battleState.playerDeckId,
                        onSelect = { id ->
                            // Un deck du joueur doit être complet pour être listé : seul un deck fourni est un « deck de test »
                            pickedTestDeck = id.takeUnless { it.startsWith("player-") }
                            battleViewModel.onSelectPlayerDeck(id)
                        },
                        onClose = { testPickerOpen = false },
                    )
                }
            }
        }
    }
}
