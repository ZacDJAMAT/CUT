package com.saturne.cut

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.saturne.cut.ui.screens.gallery.CardGalleryScreen
import com.saturne.cut.ui.screens.PackOpeningScreen
import com.saturne.cut.ui.simulator.GachaSimulatorScreen
import com.saturne.cut.ui.theme.CUTTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CUTTheme {
                // currentTab : 0 = Gacha, 1 = Galerie, 2 = Simulateur
                var currentTab by remember { mutableIntStateOf(2) } // <-- Démarre direct sur le simulateur (2)
                var catalogTransferInProgress by remember { mutableStateOf(false) }

                Scaffold(
                    bottomBar = {
                        NavigationBar(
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
                                icon = { Icon(Icons.Default.Search, contentDescription = "Catalogue") },
                                label = { Text("Catalogue") }
                            )
                            NavigationBarItem(
                                selected = currentTab == 2,
                                onClick = { currentTab = 2 },
                                icon = { Icon(Icons.Default.Analytics, contentDescription = "Tests") },
                                label = { Text("Tests DEV") }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = innerPadding.calculateBottomPadding())
                    ) {
                        when (currentTab) {
                            0 -> PackOpeningScreen(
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
                            2 -> GachaSimulatorScreen() // <-- Votre nouvel écran de simulation
                        }
                    }
                }
            }
        }
    }
}