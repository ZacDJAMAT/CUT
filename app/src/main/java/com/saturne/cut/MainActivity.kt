package com.saturne.cut

import android.content.pm.ApplicationInfo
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.CardZoomHost
import com.saturne.cut.ui.screens.packopening.PackOpeningScreen
import com.saturne.cut.ui.screens.cineclap.CineClapHub
import com.saturne.cut.ui.screens.gallery.CardGalleryScreen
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

                // currentTab : 0 = Boosters, 1 = Collection, 2 = Simulateur (debug uniquement), 3 = CinéClap
                var currentTab by remember { mutableIntStateOf(0) }
                // Comme les outils de l'écran de combat : l'onglet de tests n'existe que dans une build debuggable
                val context = LocalContext.current
                val debugTools = remember(context) {
                    (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                }

                // Onglet CinéClap : une partie en cours prend tout l'écran (le hub le signale), barre de navigation comprise
                var combatFullScreen by remember { mutableStateOf(false) }
                val fullScreenCombat = currentTab == 3 && combatFullScreen

                var catalogTransferInProgress by remember { mutableStateOf(false) }
                // Centre de l'onglet Collection : les cartes d'un pack ouvert s'y envolent
                var collectionTabCenter by remember { mutableStateOf<Offset?>(null) }
                // Ouverture de pack (révélation et bilan) : la barre de navigation est retirée, l'écran prend toute la hauteur
                var packOpeningFullScreen by remember { mutableStateOf(false) }

                // L'aperçu en grand d'une carte couvre tout l'écran, barre de navigation comprise
                CardZoomHost {
                    Scaffold(
                        bottomBar = {
                            // Pendant une partie, la barre de navigation glisse hors de l'écran : l'écran occupe tout l'écran
                            // et sort vers le menu CinéClap (abandon, fin de partie, « Quitter le mode combat »).
                            // Pendant l'ouverture d'un pack, elle est retirée puis remonte pour recevoir les cartes envoyées dans la collection.
                            AnimatedVisibility(
                                visible = !packOpeningFullScreen && !fullScreenCombat,
                                enter = expandVertically(expandFrom = Alignment.Top),
                                exit = shrinkVertically(shrinkTowards = Alignment.Top),
                            ) { NavigationBar(
                                containerColor = Color(0xFF14111D),
                                contentColor = Color.White
                            ) {
                                NavigationBarItem(
                                    selected = currentTab == 0,
                                    onClick = { currentTab = 0 },
                                    icon = { Icon(Icons.Default.LocalActivity, contentDescription = "Packs") },
                                    label = { Text("Boosters") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == 1,
                                    onClick = { currentTab = 1 },
                                    modifier = Modifier.onGloballyPositioned { collectionTabCenter = it.boundsInRoot().center },
                                    icon = { Icon(Icons.Default.Collections, contentDescription = "Collection") },
                                    label = { Text("Collection") }
                                )
                                if (debugTools) NavigationBarItem(
                                    selected = currentTab == 2,
                                    onClick = { currentTab = 2 },
                                    icon = { Icon(Icons.Default.Analytics, contentDescription = "Tests") },
                                    label = { Text("Tests DEV") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == 3,
                                    onClick = { currentTab = 3 },
                                    icon = { Icon(Icons.Default.MovieFilter, contentDescription = "CinéClap") },
                                    label = { Text("CinéClap") }
                                )
                            } }
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(bottom = if (fullScreenCombat || packOpeningFullScreen) 0.dp else innerPadding.calculateBottomPadding())
                        ) {
                            when (currentTab) {
                                0 -> PackOpeningScreen(
                                    onFullScreenChange = { packOpeningFullScreen = it },
                                    collectionTabCenter = collectionTabCenter,
                                    onCatalogTransferStateChange = { isTransferring ->
                                        if (isTransferring) {
                                            catalogTransferInProgress = true
                                        } else if (catalogTransferInProgress) {
                                            catalogTransferInProgress = false
                                            currentTab = 0
                                        }
                                    },
                                )
                                1 -> CardGalleryScreen()
                                2 -> if (debugTools) GachaSimulatorScreen()
                                3 -> CineClapHub(debugTools, onFullScreenChange = { combatFullScreen = it })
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
