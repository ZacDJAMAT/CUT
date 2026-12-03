package com.saturne.cut.ui.screens.cineclap

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.data.local.BattlePrefs
import com.saturne.cut.data.repository.AiDeckRepository
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.ui.components.battle.BattleBackdrop
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.BattleSmoke
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.battle.BattleScreen
import com.saturne.cut.ui.screens.battle.BattleTestViewModel
import com.saturne.cut.ui.screens.battle.CombatMenuScreen
import com.saturne.cut.ui.screens.battle.RoomTestDialog
import com.saturne.cut.ui.screens.battle.DeckPickerDialog
import com.saturne.cut.ui.screens.battle.VERSUS_FADE_MS
import com.saturne.cut.ui.screens.battle.VersusScreen
import com.saturne.cut.ui.screens.deck.DeckScreen
import com.saturne.cut.ui.screens.deck.DeckViewModel
import kotlinx.coroutines.launch

private const val DECK_PAGE = 0
private const val BATTLE_PAGE = 1
private const val PAGE_COUNT = 2

private enum class HubStage { MENU, VERSUS, BATTLE }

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
    // Écran « Versus » entre le bouton Jouer et le plateau : la partie (annonce et chrono) ne démarre qu'après
    var inVersus by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val battlePrefs = remember { BattlePrefs(context) }
    var levelNumber by rememberSaveable { mutableIntStateOf(battlePrefs.level) }
    var preparing by remember { mutableStateOf(false) }
    var opponentFailed by remember { mutableStateOf(false) }
    LaunchedEffect(battleViewModel) { battleViewModel.setOpponentSource(AiDeckRepository(context.applicationContext)) }
    var testPickerOpen by rememberSaveable { mutableStateOf(false) }
    var roomPickerOpen by rememberSaveable { mutableStateOf(false) }
    // Deck de test choisi exprès par un développeur
    var pickedTestDeck by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(inBattle, inVersus) { onFullScreenChange(inBattle || inVersus) }
    DisposableEffect(Unit) { onDispose { onFullScreenChange(false) } }

    val activeDeck = playable?.active
    val testDeck = pickedTestDeck?.takeIf { debugTools && it == battleState.playerDeckId }
    val canPlay = activeDeck?.ready == true || testDeck != null
    val pager = rememberPagerState(initialPage = BATTLE_PAGE) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val goTo: (Int) -> Unit = { page -> scope.launch { pager.animateScrollToPage(page) } }
    BackHandler(enabled = !inBattle && !inVersus && pager.currentPage == DECK_PAGE) { goTo(BATTLE_PAGE) }

    ProvideMotionEnabled(rememberSystemMotionEnabled()) {
        Box(modifier.fillMaxSize().background(BattleColors.Ink)) {
            val stage = when {
                inBattle -> HubStage.BATTLE
                inVersus -> HubStage.VERSUS
                else -> HubStage.MENU
            }
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    // En quittant une partie, pas de fondu : le plateau montrerait la partie suivante, déjà préparée
                    if (initialState == HubStage.BATTLE) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(VERSUS_FADE_MS)) togetherWith fadeOut(tween(VERSUS_FADE_MS))
                },
                label = "hubStage",
            ) { shown ->
                when (shown) {
                    HubStage.BATTLE -> BattleScreen(onExit = { inBattle = false }, viewModel = battleViewModel, debugTools = debugTools)
                    HubStage.VERSUS -> {
                        BackHandler(enabled = inVersus) { inVersus = false }
                        VersusScreen(
                            playerName = battleState.playerName,
                            opponentName = battleState.opponentName,
                            // Retour pendant le fondu : la partie ne doit pas se lancer
                            onFinished = { if (inVersus) { inVersus = false; inBattle = true } },
                        )
                    }
                    HubStage.MENU -> Box(Modifier.fillMaxSize()) {
                        // Le décor est commun aux deux pages : il reste en place pendant qu'on glisse de l'une à l'autre
                        BattleBackdrop(Modifier.fillMaxSize())
                        BattleSmoke(Modifier.fillMaxSize())
                        Column(Modifier.fillMaxSize()) {
                            HorizontalPager(pager, Modifier.weight(1f), key = { it }) { page ->
                                when (page) {
                                    DECK_PAGE -> DeckScreen(deckViewModel)
                                    else -> CombatMenuScreen(
                                        deck = activeDeck, canPlay = canPlay, background = false,
                                        // L'écran « Versus » ne s'ouvre qu'une fois le deck adverse tiré
                                        onPlay = {
                                            if (!preparing) {
                                                preparing = true
                                                opponentFailed = false
                                                scope.launch {
                                                    val ready = battleViewModel.prepareMatch(DifficultyLevel.of(levelNumber))
                                                    preparing = false
                                                    opponentFailed = !ready
                                                    if (ready) inVersus = true
                                                }
                                            }
                                        },
                                        level = DifficultyLevel.of(levelNumber),
                                        onLevelChange = {
                                            levelNumber = it.number
                                            battlePrefs.level = it.number
                                            opponentFailed = false
                                        },
                                        preparing = preparing,
                                        opponentFailed = opponentFailed,
                                        onEditDeck = { goTo(DECK_PAGE) },
                                        onTestDecks = if (debugTools) ({ testPickerOpen = true }) else null,
                                        onTestRooms = if (debugTools) ({ roomPickerOpen = true }) else null,
                                        testDeckName = testDeck?.let { battleState.playerName },
                                        onClearTestDeck = {
                                            pickedTestDeck = null
                                            playable?.activeId?.let(battleViewModel::onSelectPlayerDeck)
                                        },
                                    )
                                }
                            }
                            val tabs = cineClapTabs(deckAlert = activeDeck != null && !activeDeck.ready)
                            CineClapNavBar(tabs, position = { pager.currentPage + pager.currentPageOffsetFraction }, onSelect = goTo)
                        }
                        if (debugTools && roomPickerOpen) {
                            // Aucun deck valide requis : la partie part tout de suite, sans écran « Versus »
                            RoomTestDialog(
                                onStart = { setup ->
                                    roomPickerOpen = false
                                    battleViewModel.startRoomTest(setup)
                                    inBattle = true
                                },
                                onClose = { roomPickerOpen = false },
                            )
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
    }
}
