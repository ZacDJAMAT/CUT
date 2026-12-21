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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.data.local.BattlePrefs
import com.saturne.cut.data.repository.AiDeckRepository
import com.saturne.cut.domain.battle.ai.DifficultyLevel
import com.saturne.cut.domain.deck.OpponentDeckSetting
import com.saturne.cut.domain.tutorial.CineClapPage
import com.saturne.cut.ui.components.battle.board.BattleBackdrop
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.board.BattleSmoke
import com.saturne.cut.ui.components.battle.ProvideMotionEnabled
import com.saturne.cut.ui.components.battle.rememberSystemMotionEnabled
import com.saturne.cut.ui.screens.battle.BattleScreen
import com.saturne.cut.ui.screens.battle.BattleViewModel
import com.saturne.cut.ui.screens.battle.menu.CombatMenuScreen
import com.saturne.cut.ui.screens.battle.devtools.RoomTestDialog
import com.saturne.cut.ui.screens.battle.devtools.DeckPickerDialog
import com.saturne.cut.ui.screens.battle.menu.VERSUS_FADE_MS
import com.saturne.cut.ui.screens.battle.menu.VersusScreen
import com.saturne.cut.ui.screens.deck.DeckScreen
import com.saturne.cut.ui.screens.deck.DeckViewModel
import kotlinx.coroutines.launch

private const val DECK_PAGE = 0
private const val BATTLE_PAGE = 1
private const val PAGE_COUNT = 2

private enum class HubStage { MENU, VERSUS, BATTLE, ONLINE }

private fun cineClapPageOf(index: Int): CineClapPage = if (index == DECK_PAGE) CineClapPage.DECK else CineClapPage.BATTLE

private fun indexOf(page: CineClapPage): Int = when (page) {
    CineClapPage.DECK -> DECK_PAGE
    CineClapPage.BATTLE -> BATTLE_PAGE
}

/**
 * L'onglet CinéClap de l'app : deux pages côte à côte, le **Deck** et la **Bataille de salles**, qu'on atteint en glissant ou en
 * touchant la barre du jeu posée au-dessus de celle de l'app. Une partie prend tout l'écran : [onFullScreenChange] prévient l'app
 * de retirer sa barre de navigation (la barre du jeu disparaît aussi).
 *
 * Le deck affiché sur la page Deck est celui avec lequel on joue. Une version de développement ([debugTools]) peut jouer sans deck
 * complet, mais seulement avec un deck fourni choisi exprès dans « Decks de test » : jamais par défaut.
 */
@Composable
fun CineClapHub(
    debugTools: Boolean,
    onFullScreenChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Place de la barre de navigation, en bas : fixe, que la barre soit affichée ou non, pour que le menu ne bouge pas quand elle revient. */
    contentBottomPadding: Dp = 0.dp,
    /** Pseudo du compte, nom du joueur au combat ; null : le nom du deck. */
    accountName: String? = null,
    /** « Revoir le tutoriel » sur la page Bataille ; null : pas de bouton. */
    onReplayTutorial: (() -> Unit)? = null,
    /** Page à afficher, demandée par le tutoriel ; null : aucune demande. */
    pageRequest: CineClapPage? = null,
    /** Page posée (après un glissement), null quand le hub quitte l'écran : le tutoriel suit la visite ainsi. */
    onPageChange: (CineClapPage?) -> Unit = {},
    /** La page Deck est (vraiment) affichée : l'application retire alors son en-tête. */
    onDeckPageChange: (Boolean) -> Unit = {},
    /** La demande [pageRequest] a été servie, ou interrompue (glissement du joueur, hub quitté) : elle ne resservira pas. */
    onPageRequestHandled: (CineClapPage) -> Unit = {},
    /** Une invitation vient d'être acceptée depuis son toast : le salon s'ouvre, quoi que montre le hub. */
    openOnline: Boolean = false,
    onOnlineOpened: () -> Unit = {},
    /** Un match en ligne occupe l'écran : les invitations attendent. */
    onOnlineMatchChange: (Boolean) -> Unit = {},
    /** Une partie contre l'IA (ou son écran « Versus ») est affichée. */
    onSoloMatchChange: (Boolean) -> Unit = {},
    /** Hauteur de l'en-tête de l'app, en haut : le décor passe dessous, les pages du menu commencent après. */
    contentTopPadding: Dp = 0.dp,
    /** « Contre un ami » et « En ligne » sont proposés (comptes disponibles, hors tutoriel) ; faux : la page reste sans eux. */
    onlineEnabled: Boolean = false,
) {
    // Le même ViewModel sert au menu (choix du deck) et à la partie : le deck choisi y reste
    val battleViewModel: BattleViewModel = viewModel()
    val deckViewModel: DeckViewModel = viewModel()
    val playable by deckViewModel.playable.collectAsState()
    LaunchedEffect(playable) { playable?.let { battleViewModel.setPlayerDecks(it.decks, it.activeId) } }
    LaunchedEffect(accountName) { battleViewModel.setPlayerName(accountName) }
    val battleState by battleViewModel.uiState.collectAsState()

    var inBattle by rememberSaveable { mutableStateOf(false) }
    // Écran « Versus » entre le bouton Jouer et le plateau : la partie (annonce et chrono) ne démarre qu'après
    var inVersus by rememberSaveable { mutableStateOf(false) }
    // Salon et partie en ligne, plein écran ; après la mort du processus, le salon propose la reprise
    var inOnline by rememberSaveable { mutableStateOf(false) }
    // Le salon s'ouvre sur « Mes amis » quand il vient de « Ajouter »
    var onlineOnFriends by rememberSaveable { mutableStateOf(false) }
    var onlineSearching by rememberSaveable { mutableStateOf(false) }
    val deckState by deckViewModel.uiState.collectAsState()
    val context = LocalContext.current
    val battlePrefs = remember { BattlePrefs(context) }
    var levelNumber by rememberSaveable { mutableIntStateOf(battlePrefs.level) }
    var deckSettingRank by rememberSaveable { mutableIntStateOf(battlePrefs.deckSetting) }
    var preparing by remember { mutableStateOf(false) }
    var opponentFailed by remember { mutableStateOf(false) }
    LaunchedEffect(battleViewModel) { battleViewModel.setOpponentSource(AiDeckRepository(context.applicationContext)) }
    var testPickerOpen by rememberSaveable { mutableStateOf(false) }
    var roomPickerOpen by rememberSaveable { mutableStateOf(false) }
    // Deck de test choisi exprès par un développeur
    var pickedTestDeck by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(inBattle, inVersus, inOnline) { onFullScreenChange(inBattle || inVersus || inOnline) }
    val soloMatchChange by rememberUpdatedState(onSoloMatchChange)
    DisposableEffect(inBattle || inVersus) {
        soloMatchChange(inBattle || inVersus)
        onDispose { soloMatchChange(false) }
    }
    val onlineOpened by rememberUpdatedState(onOnlineOpened)
    LaunchedEffect(openOnline) {
        if (!openOnline) return@LaunchedEffect
        inBattle = false
        inVersus = false
        onlineOnFriends = false
        onlineSearching = false
        inOnline = true
        onlineOpened()
    }
    // En sortant (partie, salon, Versus), l'application est prévenue dans le même geste que le changement d'écran : l'en-tête, la barre
    // de navigation et le menu reviennent ensemble, au lieu de se remettre en place l'un après l'autre sur deux images (le flash).
    val leaveFullScreen: () -> Unit = { onFullScreenChange(false) }
    DisposableEffect(Unit) { onDispose { onFullScreenChange(false) } }

    val activeDeck = playable?.active
    val testDeck = pickedTestDeck?.takeIf { debugTools && it == battleState.playerDeckId }
    val canPlay = activeDeck?.ready == true || testDeck != null
    val pager = rememberPagerState(initialPage = BATTLE_PAGE) { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val goTo: (Int) -> Unit = { page -> scope.launch { pager.animateScrollToPage(page) } }
    BackHandler(enabled = !inBattle && !inVersus && !inOnline && pager.currentPage == DECK_PAGE) { goTo(BATTLE_PAGE) }
    // Le tutoriel ne lit que la page posée et n'agit que par une demande de page : la partie et le menu n'en voient rien
    val pageChange by rememberUpdatedState(onPageChange)
    LaunchedEffect(pager) { snapshotFlow { pager.settledPage }.collect { pageChange(cineClapPageOf(it)) } }
    DisposableEffect(Unit) { onDispose { pageChange(null) } }
    val deckPageChange by rememberUpdatedState(onDeckPageChange)
    LaunchedEffect(pager) { snapshotFlow { pager.currentPage == DECK_PAGE }.collect { deckPageChange(it) } }
    DisposableEffect(Unit) { onDispose { deckPageChange(false) } }
    val motion = rememberSystemMotionEnabled()
    // Animations réduites : la page demandée par le tutoriel s'affiche sans glissement
    val requestHandled by rememberUpdatedState(onPageRequestHandled)
    LaunchedEffect(pageRequest) {
        val request = pageRequest ?: return@LaunchedEffect
        try {
            if (motion) pager.animateScrollToPage(indexOf(request)) else pager.scrollToPage(indexOf(request))
        } finally {
            // Aussi quand un glissement du joueur coupe le défilement : la demande n'attend pas un prochain passage
            requestHandled(request)
        }
    }

    ProvideMotionEnabled(motion) {
        Box(modifier.fillMaxSize().background(BattleColors.Ink)) {
            val stage = when {
                inBattle -> HubStage.BATTLE
                inVersus -> HubStage.VERSUS
                inOnline -> HubStage.ONLINE
                else -> HubStage.MENU
            }
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    // En quittant une partie, pas de fondu : le plateau montrerait la partie suivante, déjà préparée (en ligne : le salon)
                    if (initialState == HubStage.BATTLE || initialState == HubStage.ONLINE) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn(tween(VERSUS_FADE_MS)) togetherWith fadeOut(tween(VERSUS_FADE_MS))
                },
                label = "hubStage",
            ) { shown ->
                when (shown) {
                    HubStage.BATTLE -> BattleScreen(onExit = { inBattle = false; if (!inVersus && !inOnline) leaveFullScreen() }, viewModel = battleViewModel)
                    HubStage.ONLINE -> OnlineHubStage(
                        onExit = { inOnline = false; if (!inBattle && !inVersus) leaveFullScreen() },
                        startOnFriends = onlineOnFriends,
                        startSearching = onlineSearching,
                        onMatchChange = onOnlineMatchChange,
                        onEditDeck = {
                            inOnline = false
                            if (!inBattle && !inVersus) leaveFullScreen()
                            // Le pager n'est pas affiché pendant le salon : la page Deck est posée sans glissement
                            scope.launch { pager.scrollToPage(DECK_PAGE) }
                        },
                    )
                    HubStage.VERSUS -> {
                        BackHandler(enabled = inVersus) { inVersus = false; if (!inBattle && !inOnline) leaveFullScreen() }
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
                        Column(Modifier.fillMaxSize().padding(bottom = contentBottomPadding)) {
                            // Les deux pages restent en place : la page Bataille ne se recharge pas quand on revient du Deck
                            HorizontalPager(pager, Modifier.weight(1f), beyondViewportPageCount = 1, key = { it }) { page ->
                                when (page) {
                                    DECK_PAGE -> DeckScreen(deckViewModel)
                                    else -> CombatMenuScreen(
                                        // Le haut (barre d'état comprise) est dans cette marge : la page ne le compte pas une seconde fois
                                        modifier = Modifier.padding(top = contentTopPadding).consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
                                        deck = activeDeck, decks = deckState.decks, onSelectDeck = deckViewModel::onSelectDeck,
                                        canPlay = canPlay, background = false,
                                        friendsSection = if (onlineEnabled) {
                                            { onDeckMissing -> FriendsSection(onOpenOnline = { onFriends -> onlineOnFriends = onFriends; onlineSearching = false; inOnline = true }, onDeckMissing = onDeckMissing) }
                                        } else null,
                                        onPlayOnline = { onlineOnFriends = false; onlineSearching = true; inOnline = true },
                                        onReplayTutorial = onReplayTutorial,
                                        // L'écran « Versus » ne s'ouvre qu'une fois le deck adverse tiré
                                        onPlay = {
                                            if (!preparing) {
                                                preparing = true
                                                opponentFailed = false
                                                scope.launch {
                                                    val ready = battleViewModel.prepareMatch(DifficultyLevel.of(levelNumber), OpponentDeckSetting.of(deckSettingRank))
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
                                        deckSetting = OpponentDeckSetting.of(deckSettingRank),
                                        onDeckSettingChange = {
                                            deckSettingRank = it.ordinal
                                            battlePrefs.deckSetting = it.ordinal
                                            opponentFailed = false
                                        },
                                        preparing = preparing,
                                        opponentFailed = opponentFailed,
                                        onEditDeck = { goTo(DECK_PAGE) },
                                        onTestDecks = if (debugTools) ({ testPickerOpen = true }) else null,
                                        onTestRooms = if (debugTools) ({ roomPickerOpen = true }) else null,
                                        testDeckName = testDeck?.let { id -> battleState.decks.firstOrNull { it.id == id }?.name },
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
