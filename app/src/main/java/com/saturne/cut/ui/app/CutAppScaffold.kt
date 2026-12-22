package com.saturne.cut.ui.app

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.saturne.cut.R
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.appContainer
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.domain.wallet.Wallet
import com.saturne.cut.ui.components.LocalWallet
import com.saturne.cut.ui.components.CardZoomHost
import com.saturne.cut.ui.components.AppHeader
import com.saturne.cut.ui.components.AppHeaderDefaults
import com.saturne.cut.ui.components.PackStockIndicator
import com.saturne.cut.domain.gacha.model.StockReading
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.sheet.SheetColors
import kotlinx.coroutines.flow.StateFlow
import com.saturne.cut.ui.components.TouchBlocker
import com.saturne.cut.ui.components.toast.LocalToaster
import com.saturne.cut.ui.components.toast.ToastHost
import com.saturne.cut.ui.components.toast.Toaster
import com.saturne.cut.ui.screens.cineclap.CineClapHub
import com.saturne.cut.ui.screens.online.LobbyStep
import com.saturne.cut.ui.screens.online.onlineLobbyViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.saturne.cut.ui.screens.gallery.CardGalleryScreen
import com.saturne.cut.ui.screens.packopening.PackOpeningScreen
import com.saturne.cut.ui.screens.profile.ProfileScreen
import com.saturne.cut.ui.screens.shop.ShopScreen
import com.saturne.cut.ui.screens.tutorial.ShellSignals
import com.saturne.cut.ui.screens.tutorial.TutorialBattleStage
import com.saturne.cut.ui.screens.tutorial.TutorialViewModel

/**
 * Racine de l'app : connexion obligatoire ([SessionGate]), puis la coque de la session ouverte. Tout l'état de la coque et
 * des écrans appartient à la session : un autre compte repart d'écrans neufs.
 */
@Composable
fun CutAppScaffold(
    modifier: Modifier = Modifier,
    appSessionViewModel: AppSessionViewModel = viewModel(),
) {
    // Droits selon le rôle du compte (AccessPolicy), et aiguillage de connexion
    val chrome by appSessionViewModel.uiState.collectAsState()
    SessionGate(chrome.gate, chrome.sessionKey) {
        // Le portefeuille est lu par les écrans qui en ont besoin (la cagnotte du combat), pas par la coque
        CompositionLocalProvider(LocalWallet provides appSessionViewModel.wallet) {
            CutAppShell(chrome, appSessionViewModel.wallet, appSessionViewModel::setWallet, modifier)
        }
    }
}

/**
 * Coque de l'app : en-tête de monnaie, barre de navigation à cinq onglets et contenu de l'onglet courant.
 * Chaque onglet, hors Combat, garde son état sauvegardé (défilement, filtres, sous-page) quand on le quitte
 * et à la rotation. Après la mort du processus, les sous-pages réservées du Profil ne sont pas rétablies :
 * le rôle est rechargé et, faute de droit au premier affichage, le Profil revient à son accueil.
 */
@Composable
private fun CutAppShell(
    chrome: AppChromeState,
    wallet: StateFlow<Wallet>,
    onSetWallet: (billets: Int, statuettes: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val access = chrome.access
    val nav = rememberAppNavigationState()
    val tabStates = rememberSaveableStateHolder()
    // Tutoriel de l'app : à la portée de la session, lancé dès qu'elle est prête (packs de bienvenue, partie, deck)
    val context = LocalContext.current
    val tutorial: TutorialViewModel = viewModel { TutorialViewModel(TutorialPrefs(context.applicationContext)) }
    val tuto by tutorial.uiState.collectAsState()
    val cineClapPages = remember { CineClapPageLink() }
    var deckPageShown by remember { mutableStateOf(false) }
    // Combat en ligne : seulement si la build a Firebase (sinon aucun bouton)
    val onlineAvailable = remember(context) { context.appContainer.onlineMatches != null }
    val packStock = remember(context) { context.appContainer.packStock.stockUpdates }
    ShellSignals(tutorial, nav.currentTab.toShellTab())
    // Tutoriel en cours : la barre de navigation n'accepte que l'onglet qu'il montre (Boosters, puis Combat)
    val lockedTab = tuto.lockedTab?.toAppTab()

    // Composé avant les écrans : leurs propres « Retour » (sous-pages, aperçu, partie) passent en priorité
    BackHandler(enabled = rootBackEnabled(nav.currentTab, nav.inGame)) { nav.selectTab(ROOT_BACK_TARGET) }

    // L'aperçu en grand d'une carte couvre tout l'écran, barre de navigation comprise
    val toaster = remember { Toaster() }
    val lobby = onlineLobbyViewModel()
    // Seulement ce dont le toast a besoin : le reste du salon ne recompose pas la coque
    val joining by remember(lobby) {
        lobby.uiState.map { it.step.let { step -> step != LobbyStep.Home && step != LobbyStep.Searching && step !is LobbyStep.Hosting } }.distinctUntilChanged()
    }.collectAsState(initial = false)
    // Match en ligne non terminé (app rouverte, processus tué) : sans choix, l'app ouvre le combat en ligne, qui le reprend
    val resumableMatch by remember(lobby) { lobby.uiState.map { it.resumable != null }.distinctUntilChanged() }.collectAsState(initial = false)
    var onlineMatchShown by remember { mutableStateOf(false) }
    var openOnline by remember { mutableStateOf(false) }
    var soloMatchShown by remember { mutableStateOf(false) }
    val signedIn = chrome.displayName != null
    LaunchedEffect(resumableMatch, signedIn, tuto.active) {
        if (onlineAvailable && resumableMatch && signedIn && !tuto.active && !onlineMatchShown && !soloMatchShown) {
            nav.selectTab(AppTab.COMBAT)
            openOnline = true
        }
    }
    // En partie : les amis le voient, et aucun défi ne m'est envoyé
    val inMatch = soloMatchShown || onlineMatchShown || tuto.inMatch
    val presence = context.appContainer.presenceBeacon
    DisposableEffect(presence, inMatch) {
        presence.setBusy(inMatch)
        onDispose { presence.setBusy(false) }
    }
    // Les toasts passent par-dessus tout, aperçu de carte et tutoriel compris
    ToastLayer(toaster) {
        // Sous le fournisseur : hors de lui, les invitations partiraient dans un toaster que rien n'affiche
        InviteToasts(
            context.appContainer.inviteWatcher.invites,
            active = !tuto.active && !onlineMatchShown && !joining && !nav.packCardsInFlight,
            onJoin = {
                lobby.onAcceptInvite(it)
                nav.selectTab(AppTab.COMBAT)
                openOnline = true
            },
            onDecline = lobby::onDeclineInvite,
        )
        CardZoomHost {
            // La visite du tutoriel couvre toute l'app, barre de navigation comprise
            AppTutorialHost(tutorial, nav, cineClapPages) {
                Scaffold(
                    modifier = modifier,
                    bottomBar = {
                        // Pendant une partie, la barre de navigation disparaît : l'écran de partie occupe tout l'écran
                        // et sort vers le menu CinéClap (abandon, fin de partie, « Quitter le mode combat »).
                        // Pendant l'ouverture d'un pack, elle est retirée puis remonte pour recevoir les cartes envoyées dans la collection.
                        // Sans animation : la page garde une taille nette, rien ne glisse ni ne saute quand la barre apparaît ou disparaît
                        if (!nav.packOpeningFullScreen && !nav.inGame) {
                            Box {
                                CutNavigationBar(
                                    currentTab = nav.currentTab,
                                    // Garde aussi côté action : TalkBack active un onglet par la sémantique, sans passer par les gestes
                                    onTabSelected = { tab ->
                                        if (!nav.packCardsInFlight && (lockedTab == null || tab == lockedTab)) {
                                            nav.selectTab(tab)
                                            // Dès le toucher : le menu CinéClap ne s'affiche pas une image avant la partie du tutoriel
                                            tutorial.onTabOpened(tab.toShellTab())
                                        }
                                    },
                                    chrome = chrome,
                                    onCollectionTabPositioned = { nav.collectionTabCenter = it },
                                )
                                // Pendant l'envoi des cartes vers la collection, un onglet touché interromprait leur vol
                                // Packs de bienvenue ouverts librement : la barre reste inerte jusqu'au dernier
                                if (nav.packCardsInFlight || tuto.freeContent) TouchBlocker()
                            }
                        }
                    }
                ) { innerPadding ->
                    val fullScreen = nav.inGame || nav.packOpeningFullScreen
                    val bottom = if (fullScreen) 0.dp else innerPadding.calculateBottomPadding()
                    // Le menu CinéClap garde la place de la barre même quand elle est retirée (partie, salon) : au retour, la barre
                    // revient par-dessus cette place déjà réservée, et le menu ne rebondit plus
                    var barPlace by remember { mutableStateOf(bottom) }
                    if (!fullScreen && barPlace != bottom) barPlace = bottom
                    val hubOwnsBottom = nav.currentTab == AppTab.COMBAT && !tuto.inMatch
                    // Fond de la page sous l'en-tête transparent : celui de l'onglet, pour que rien ne sépare l'en-tête de la page
                    Box(Modifier.fillMaxSize().background(backgroundOf(nav.currentTab)).padding(bottom = if (hubOwnsBottom) 0.dp else bottom)) {
                        // En-tête commun à tous les menus ; une partie et l'ouverture d'un pack le retirent (plein écran)
                        // La page Deck de CinéClap a besoin de tout l'écran : l'en-tête s'efface quand elle est affichée
                        val showHeader = !fullScreen && !(nav.currentTab == AppTab.COMBAT && deckPageShown && !tuto.inMatch)
                        val headerHeight = if (showHeader) AppHeaderDefaults.totalHeight else 0.dp
                        // Combat dessine son décor jusque sous l'en-tête et place ses pages lui-même ; les autres pages commencent dessous
                        val belowHeader = if (nav.currentTab == AppTab.COMBAT) 0.dp else headerHeight
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = belowHeader)
                                // Boosters, Boutique, Collection et Profil : le bas est déjà pris par la barre, leurs pages ne le comptent pas une seconde fois
                                .then(if (tabOwnsShellInsets(nav.currentTab)) Modifier.consumeWindowInsets(PaddingValues(bottom = bottom)) else Modifier)
                                // Le haut (barre d'état, encoche) est déjà pris par l'en-tête : les pages ne le comptent pas une seconde fois
                                // Le hub CinéClap le gère lui-même, page par page : la page Deck, sans en-tête, garde la barre d'état à elle
                                .then(
                                    if (showHeader && !(nav.currentTab == AppTab.COMBAT && !tuto.inMatch)) {
                                        Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                                    } else Modifier,
                                )
                        ) {
                            when (val tab = nav.currentTab) {
                                AppTab.BOOSTERS -> tabStates.SaveableStateProvider(tab.name) {
                                    PackOpeningScreen(
                                        onCatalogTransferStateChange = { nav.packCardsInFlight = it },
                                        onFullScreenChange = { nav.packOpeningFullScreen = it },
                                        collectionTabCenter = nav.collectionTabCenter,
                                        starterPacks = tuto.wantsStarterPacks,
                                        onStarterPacksDone = tutorial::onStarterPacksOpened,
                                    )
                                }
                                // Même plein écran et même envoi vers la collection que les Boosters, pour un pack payé
                                AppTab.SHOP -> tabStates.SaveableStateProvider(tab.name) {
                                    ShopScreen(
                                        onCatalogTransferStateChange = { nav.packCardsInFlight = it },
                                        onFullScreenChange = { nav.packOpeningFullScreen = it },
                                        collectionTabCenter = nav.collectionTabCenter,
                                    )
                                }
                                AppTab.COLLECTION -> tabStates.SaveableStateProvider(tab.name) { CardGalleryScreen() }
                                // Combat hors du conteneur d'état, comme avant : son état n'est pas conservé hors de l'onglet.
                                // Le hub signale une partie (ou l'écran Versus) en plein écran : la barre de navigation se retire.
                                // La partie du tutoriel prend la place du hub, avec son propre combat ; le hub, lui, est appelé comme avant.
                                AppTab.COMBAT -> if (tuto.inMatch) {
                                    TutorialBattleStage(tutorial, onFullScreenChange = { nav.inBattle = it })
                                } else {
                                    CineClapHub(
                                        access.battleDebugTools, onFullScreenChange = { nav.inBattle = it },
                                        contentBottomPadding = if (fullScreen) barPlace else bottom,
                                        contentTopPadding = AppHeaderDefaults.totalHeight,
                                        onDeckPageChange = { deckPageShown = it },
                                        accountName = chrome.displayName,
                                        onReplayTutorial = tutorial::onReplayRequested,
                                        pageRequest = cineClapPages.request,
                                        onPageChange = cineClapPages::onPageChange,
                                        onPageRequestHandled = cineClapPages::onRequestHandled,
                                        openOnline = openOnline,
                                        onOnlineOpened = { openOnline = false },
                                        onOnlineMatchChange = { onlineMatchShown = it },
                                        onSoloMatchChange = { soloMatchShown = it },
                                        // Pendant le tutoriel, le menu Combat reste celui qu'il présente
                                        onlineEnabled = onlineAvailable && !tuto.active,
                                    )
                                }
                                AppTab.PROFILE -> tabStates.SaveableStateProvider(tab.name) {
                                    ProfileScreen()
                                }
                            }
                        }
                        if (showHeader) {
                            WalletHeader(
                                titleOf(nav.currentTab), wallet, packStock, Modifier.align(Alignment.TopStart),
                                onSetWallet = if (access.editWallet) onSetWallet else null,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Pose le [toaster] pour les écrans et l'affiche en haut, par-dessus [content]. */
@Composable
private fun ToastLayer(toaster: Toaster, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalToaster provides toaster) {
        Box(Modifier.fillMaxSize()) {
            content()
            ToastHost(toaster, Modifier.align(Alignment.TopCenter))
        }
    }
}

/**
 * En-tête commun : seul à lire le portefeuille et le stock de packs, leurs changements ne recomposent donc pas la coque.
 * Un administrateur ([onSetWallet] non nul) touche les monnaies pour inscrire son solde.
 * Le stock est lu dans sa section ([PackStockHeader]) : son compte à rebours ne recompose que lui.
 */
@Composable
private fun WalletHeader(
    title: String,
    wallet: StateFlow<Wallet>,
    packStock: StateFlow<StockReading>,
    modifier: Modifier = Modifier,
    onSetWallet: ((billets: Int, statuettes: Int) -> Unit)? = null,
) {
    val current by wallet.collectAsState()
    var editing by remember { mutableStateOf(false) }
    AppHeader(
        title, current, modifier, packs = { PackStockHeader(packStock) },
        onWalletClick = if (onSetWallet != null) ({ editing = true }) else null,
    )
    if (editing && onSetWallet != null) {
        WalletEditDialog(
            current,
            onSave = { billets, statuettes ->
                onSetWallet(billets, statuettes)
                editing = false
            },
            onDismiss = { editing = false },
        )
    }
}

/** Packs du joueur dans l'en-tête, sur tous les onglets. */
@Composable
private fun PackStockHeader(packStock: StateFlow<StockReading>) {
    val reading by packStock.collectAsState()
    PackStockIndicator(reading.stock)
}

@Composable
private fun titleOf(tab: AppTab): String = stringResource(
    when (tab) {
        AppTab.BOOSTERS -> R.string.tab_boosters
        AppTab.SHOP -> R.string.tab_shop
        AppTab.COLLECTION -> R.string.tab_collection
        AppTab.COMBAT -> R.string.tab_combat
        AppTab.PROFILE -> R.string.tab_profile
    },
)

/** Fond de la page de l'onglet : celui que l'écran dessine lui-même, repris derrière l'en-tête. */
private fun backgroundOf(tab: AppTab): Color = when (tab) {
    AppTab.BOOSTERS, AppTab.SHOP -> BOOSTERS_BACKGROUND
    AppTab.COMBAT -> BattleColors.Ink
    AppTab.COLLECTION, AppTab.PROFILE -> SheetColors.Background
}

/** Fond de l'onglet Boosters (`PackOpeningColors.Background`, privé à son écran). */
private val BOOSTERS_BACKGROUND = Color(0xFF0A090F)
