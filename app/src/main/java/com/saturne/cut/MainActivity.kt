package com.saturne.cut

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.ui.app.AppSessionViewModel
import com.saturne.cut.ui.app.AppTab
import com.saturne.cut.ui.app.CutNavigationBar
import com.saturne.cut.ui.components.CardZoomHost
import com.saturne.cut.ui.screens.packopening.PackOpeningScreen
import com.saturne.cut.ui.screens.cineclap.CineClapHub
import com.saturne.cut.ui.screens.gallery.CardGalleryScreen
import com.saturne.cut.ui.screens.profile.ProfileScreen
import com.saturne.cut.ui.screens.splash.CutSplashScreen
import com.saturne.cut.ui.screens.simulator.GachaSimulatorScreen
import com.saturne.cut.ui.theme.CUTTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Écran de démarrage personnalisé (thème Theme.CUT.Starting) : à installer avant super.onCreate
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CUTTheme {
                var splashDone by rememberSaveable { mutableStateOf(false) }

                var currentTab by remember { mutableStateOf(AppTab.BOOSTERS) }
                // Droits selon le rôle du compte ; une build debuggable garde tous ses outils (AccessPolicy)
                val appSessionViewModel: AppSessionViewModel = viewModel()
                val chrome by appSessionViewModel.uiState.collectAsState()
                val access = chrome.access
                // Rôle retiré pendant que l'onglet de tests est ouvert : retour aux boosters
                LaunchedEffect(access.devTab) {
                    if (!access.devTab && currentTab == AppTab.DEV_TESTS) currentTab = AppTab.BOOSTERS
                }

                // Onglet CinéClap : une partie en cours prend tout l'écran (le hub le signale), barre de navigation comprise
                var combatFullScreen by remember { mutableStateOf(false) }
                val fullScreenCombat = currentTab == AppTab.COMBAT && combatFullScreen

                var catalogTransferInProgress by remember { mutableStateOf(false) }
                // Centre de l'onglet Collection : les cartes d'un pack ouvert s'y envolent
                var collectionTabCenter by remember { mutableStateOf<Offset?>(null) }
                // Ouverture de pack (révélation et bilan) : la barre de navigation est retirée, l'écran prend toute la hauteur
                var packOpeningFullScreen by remember { mutableStateOf(false) }

                // L'aperçu en grand d'une carte couvre tout l'écran, barre de navigation comprise
                CardZoomHost {
                    Scaffold(
                        bottomBar = {
                            // Pendant une partie, la barre de navigation glisse hors de l'écran : l'écran de partie occupe tout l'écran
                            // et sort vers le menu CinéClap (abandon, fin de partie, « Quitter le mode combat »).
                            // Pendant l'ouverture d'un pack, elle est retirée puis remonte pour recevoir les cartes envoyées dans la collection.
                            AnimatedVisibility(
                                visible = !packOpeningFullScreen && !fullScreenCombat,
                                enter = expandVertically(expandFrom = Alignment.Top),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top),
                            ) {
                                CutNavigationBar(
                                    currentTab = currentTab,
                                    onTabSelected = { currentTab = it },
                                    showDevTab = access.devTab,
                                    chrome = chrome,
                                    onCollectionTabPositioned = { collectionTabCenter = it },
                                )
                            }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = if (fullScreenCombat || packOpeningFullScreen) 0.dp else innerPadding.calculateBottomPadding())
                        ) {
                            when (currentTab) {
                                AppTab.BOOSTERS -> PackOpeningScreen(
                                    onFullScreenChange = { packOpeningFullScreen = it },
                                    collectionTabCenter = collectionTabCenter,
                                    onCatalogTransferStateChange = { isTransferring ->
                                        if (isTransferring) {
                                            catalogTransferInProgress = true
                                        } else if (catalogTransferInProgress) {
                                            catalogTransferInProgress = false
                                            currentTab = AppTab.BOOSTERS
                                        }
                                    },
                                )
                                AppTab.COLLECTION -> CardGalleryScreen()
                                AppTab.DEV_TESTS -> if (access.devTab) GachaSimulatorScreen()
                                AppTab.COMBAT -> CineClapHub(access.battleDebugTools, onFullScreenChange = { combatFullScreen = it })
                                AppTab.PROFILE -> ProfileScreen()
                            }
                        }
                    }
                }

                // Écran de démarrage animé, par-dessus l'app qui se charge derrière (rejoué seulement à un nouveau lancement)
                if (!splashDone) CutSplashScreen(onFinished = { splashDone = true })
            }
        }
    }
}
