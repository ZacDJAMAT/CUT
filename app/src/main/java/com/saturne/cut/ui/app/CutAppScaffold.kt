package com.saturne.cut.ui.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.data.local.TutorialPrefs
import com.saturne.cut.domain.gacha.StarterPacks
import com.saturne.cut.ui.components.CardZoomHost
import com.saturne.cut.ui.components.TouchBlocker
import com.saturne.cut.ui.screens.cineclap.CineClapHub
import com.saturne.cut.ui.screens.gallery.CardGalleryScreen
import com.saturne.cut.ui.screens.packopening.PackOpeningScreen
import com.saturne.cut.ui.screens.profile.ProfileScreen
import com.saturne.cut.ui.screens.tutorial.TutorialBattleStage
import com.saturne.cut.ui.screens.tutorial.TutorialViewModel

/**
 * Coque de l'app : barre de navigation à quatre onglets et contenu de l'onglet courant.
 * Chaque onglet, hors Combat, garde son état sauvegardé (défilement, filtres, sous-page) quand on le quitte
 * et à la rotation. Après la mort du processus, les sous-pages réservées du Profil ne sont pas rétablies :
 * le rôle est rechargé et, faute de droit au premier affichage, le Profil revient à son accueil.
 */
@Composable
fun CutAppScaffold(
    modifier: Modifier = Modifier,
    appSessionViewModel: AppSessionViewModel = viewModel(),
) {
    // Droits selon le rôle du compte (AccessPolicy)
    val chrome by appSessionViewModel.uiState.collectAsState()
    val access = chrome.access
    val nav = rememberAppNavigationState()
    val tabStates = rememberSaveableStateHolder()
    // Tutoriel CinéClap : à la portée de l'activité, lancé à la première ouverture de l'onglet Combat
    val context = LocalContext.current
    val tutorial: TutorialViewModel = viewModel { TutorialViewModel(TutorialPrefs(context.applicationContext)) }
    val tuto by tutorial.uiState.collectAsState()
    val cineClapPages = remember { CineClapPageLink() }
    // Le tutoriel commence à la première ouverture de l'onglet Combat par les packs de départ : obligatoires, le joueur reste
    // sur les boosters jusqu'au dernier. Ils lui donnent de quoi composer son premier deck, ce que le tutoriel lui fait
    // faire ensuite ; l'onglet Combat se rouvre alors tout seul.
    val tutorialPrefs = remember { TutorialPrefs(context.applicationContext) }
    var starterLocked by remember { mutableStateOf(false) }
    /** Vrai si l'ouverture de l'onglet Combat est remplacée par les packs de départ (le joueur est ramené aux boosters). */
    fun diverToStarterPacks(): Boolean {
        if (!StarterPacks.isDue(tutorialPrefs.stage, tutorialPrefs.starterPacksOpened)) return false
        starterLocked = true
        nav.selectTab(AppTab.BOOSTERS)
        return true
    }
    // Aussi à la restauration (onglet Combat déjà ouvert) ; sans effet si un tutoriel est en cours ou terminé
    LaunchedEffect(nav.currentTab) {
        if (nav.currentTab == AppTab.COMBAT && !diverToStarterPacks()) tutorial.onCombatTabOpened()
    }

    // Composé avant les écrans : leurs propres « Retour » (sous-pages, aperçu, partie) passent en priorité
    BackHandler(enabled = rootBackEnabled(nav.currentTab, nav.inGame)) { nav.selectTab(ROOT_BACK_TARGET) }

    // L'aperçu en grand d'une carte couvre tout l'écran, barre de navigation comprise
    CardZoomHost {
        // La visite du tutoriel couvre toute l'app, barre de navigation comprise
        AppTutorialHost(tutorial, nav, cineClapPages) {
            Scaffold(
                modifier = modifier,
                bottomBar = {
                    // Pendant une partie, la barre de navigation glisse hors de l'écran : l'écran de partie occupe tout l'écran
                    // et sort vers le menu CinéClap (abandon, fin de partie, « Quitter le mode combat »).
                    // Pendant l'ouverture d'un pack, elle est retirée puis remonte pour recevoir les cartes envoyées dans la collection.
                    AnimatedVisibility(
                        visible = !nav.packOpeningFullScreen && !nav.inGame,
                        enter = expandVertically(expandFrom = Alignment.Top),
                        exit = shrinkVertically(shrinkTowards = Alignment.Top),
                    ) {
                        Box {
                            CutNavigationBar(
                                currentTab = nav.currentTab,
                                // Garde aussi côté action : TalkBack active un onglet par la sémantique, sans passer par les gestes
                                onTabSelected = { tab ->
                                    if (!nav.packCardsInFlight && !starterLocked) {
                                        // Dès le toucher : le menu CinéClap ne s'affiche pas une image avant la partie du tutoriel
                                        if (tab == AppTab.COMBAT && diverToStarterPacks()) return@CutNavigationBar
                                        nav.selectTab(tab)
                                        if (tab == AppTab.COMBAT) tutorial.onCombatTabOpened()
                                    }
                                },
                                chrome = chrome,
                                onCollectionTabPositioned = { nav.collectionTabCenter = it },
                            )
                            // Pendant l'envoi des cartes vers la collection, un onglet touché interromprait leur vol
                            if (nav.packCardsInFlight || starterLocked) TouchBlocker()
                        }
                    }
                }
            ) { innerPadding ->
                val fullScreen = nav.inGame || nav.packOpeningFullScreen
                val bottom = if (fullScreen) 0.dp else innerPadding.calculateBottomPadding()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottom)
                        // Boosters, Collection et Profil : le bas est déjà pris par la barre, leurs pages ne le comptent pas une seconde fois
                        .then(if (tabOwnsShellInsets(nav.currentTab)) Modifier.consumeWindowInsets(PaddingValues(bottom = bottom)) else Modifier)
                ) {
                    when (val tab = nav.currentTab) {
                        AppTab.BOOSTERS -> tabStates.SaveableStateProvider(tab.name) {
                            PackOpeningScreen(
                                onCatalogTransferStateChange = { nav.packCardsInFlight = it },
                                onFullScreenChange = { nav.packOpeningFullScreen = it },
                                collectionTabCenter = nav.collectionTabCenter,
                                starterPacks = starterLocked,
                                onStarterPacksDone = {
                                    starterLocked = false
                                    // L'onglet Combat s'ouvre : le tutoriel démarre (effet sur l'onglet courant)
                                    nav.selectTab(AppTab.COMBAT)
                                },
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
                                onReplayTutorial = tutorial::onReplayRequested,
                                pageRequest = cineClapPages.request,
                                onPageChange = cineClapPages::onPageChange,
                                onPageRequestHandled = cineClapPages::onRequestHandled,
                            )
                        }
                        AppTab.PROFILE -> tabStates.SaveableStateProvider(tab.name) {
                            ProfileScreen(
                                onReplayTutorial = {
                                    // Premier tutoriel pas encore fini : il reprend, par les packs de départ s'ils sont dus
                                    if (!diverToStarterPacks()) {
                                        nav.selectTab(AppTab.COMBAT)
                                        tutorial.onReplayRequested()
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
