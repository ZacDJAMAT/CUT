package com.saturne.cut

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.ui.screens.packopening.PackOpeningScreen
import com.saturne.cut.ui.screens.battle.BattleScreen
import com.saturne.cut.ui.screens.battle.BattleTestViewModel
import com.saturne.cut.ui.screens.battle.CombatMenuScreen
import com.saturne.cut.ui.screens.battle.DeckPickerDialog
import com.saturne.cut.ui.screens.gallery.CardGalleryScreen
import com.saturne.cut.ui.screens.simulator.GachaSimulatorScreen
import com.saturne.cut.ui.theme.CUTTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CUTTheme {
                // currentTab : 0 = Boosters, 1 = Collection, 2 = Simulateur (debug uniquement), 3 = Combat
                var currentTab by remember { mutableIntStateOf(0) }
                // Comme les outils de l'écran de combat : l'onglet de tests n'existe que dans une build debuggable
                val context = LocalContext.current
                val debugTools = remember(context) {
                    (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
                }

                // Onglet Combat : menu (false) ou partie en cours (true)
                var inBattle by rememberSaveable { mutableStateOf(false) }
                val inGame = currentTab == 3 && inBattle

                var catalogTransferInProgress by remember { mutableStateOf(false) }
                // Animation légendaire plein écran : la barre de navigation s'efface (sans libérer sa place, pour ne rien décaler)
                var immersiveAnimation by remember { mutableStateOf(false) }
                val navBarAlpha by animateFloatAsState(
                    targetValue = if (immersiveAnimation) 0f else 1f,
                    animationSpec = tween(250),
                    label = "navBarAlpha"
                )

                Scaffold(
                    bottomBar = {
                        // Pendant une partie, la barre de navigation est masquée : l'écran de partie occupe tout l'écran
                        // et sort vers le menu Combat (abandon, fin de partie, « Quitter le mode combat »).
                        if (!inGame) NavigationBar(
                            modifier = Modifier
                                .graphicsLayer { alpha = navBarAlpha }
                                .then(
                                    if (immersiveAnimation) {
                                        // Invisible : elle ne doit pas non plus réagir aux touchers
                                        Modifier.pointerInput(Unit) {
                                            awaitPointerEventScope {
                                                while (true) awaitPointerEvent().changes.forEach { it.consume() }
                                            }
                                        }
                                    } else Modifier
                                ),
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
                                icon = { Icon(Icons.Default.SportsKabaddi, contentDescription = "Combat") },
                                label = { Text("Combat") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = if (inGame) 0.dp else innerPadding.calculateBottomPadding())
                    ) {
                        when (currentTab) {
                            0 -> PackOpeningScreen(
                                onImmersiveChange = { immersiveAnimation = it },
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
                            3 -> {
                                // Le même ViewModel sert au menu (choix du deck) et à la partie : le deck choisi y reste
                                val battleViewModel: BattleTestViewModel = viewModel()
                                var deckPickerOpen by rememberSaveable { mutableStateOf(false) }
                                if (inBattle) {
                                    BattleScreen(onExit = { inBattle = false }, viewModel = battleViewModel)
                                } else {
                                    val battleState by battleViewModel.uiState.collectAsState()
                                    CombatMenuScreen(
                                        onPlay = { inBattle = true },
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
                        }
                    }
                }
            }
        }
    }
}
