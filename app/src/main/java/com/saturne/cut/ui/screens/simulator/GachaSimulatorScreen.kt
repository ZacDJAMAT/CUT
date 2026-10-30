package com.saturne.cut.ui.simulator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

@Composable
fun GachaSimulatorScreen(
    viewModel: GachaSimulatorViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F0D18))
            .statusBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "⚙️ SIMULATEUR DE DROP CUT",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(24.dp))

        when (val currentState = state) {
            is SimulatorUiState.LoadingPool -> {
                CircularProgressIndicator(color = Color(0xFFBF9A4A))
                Text("Chargement de la base en mémoire...", color = Color.Gray)
            }
            is SimulatorUiState.Error -> {
                Text(currentState.message, color = Color.Red)
            }
            is SimulatorUiState.Simulating -> {
                CircularProgressIndicator(
                    progress = { currentState.progress },
                    color = Color(0xFFBF9A4A)
                )
                Text("Simulation en cours...", color = Color.Gray)
            }
            is SimulatorUiState.Ready -> {
                Text("Pool prêt : ${currentState.poolSize} cartes", color = Color.Green)
                Spacer(modifier = Modifier.height(24.dp))
                SimulationControls(onSimulate = viewModel::runSimulation)
            }
            is SimulatorUiState.Result -> {
                SimulationControls(onSimulate = viewModel::runSimulation)
                Spacer(modifier = Modifier.height(16.dp))
                SimulationResultsView(stats = currentState.stats)
            }
        }
    }
}

@Composable
private fun SimulationControls(onSimulate: (Int) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        val amounts = listOf(100, 1000, 10000, 100000)
        amounts.forEach { amount ->
            Button(
                onClick = { onSimulate(amount) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF27233A))
            ) {
                Text("x$amount", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SimulationResultsView(stats: SimulationStats) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Encart Statistiques Globales
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B2E)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RÉSUMÉ GLOBAL", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Temps d'exécution : ${stats.timeTakenMs} ms", color = Color.Gray, fontSize = 12.sp)
                HorizontalDivider(color = Color.DarkGray)
                StatRow("Packs Ouverts", "${stats.packsOpened}")
                StatRow("Cartes Tirées", "${stats.totalCards}")
                StatRow("God Packs (100% Epic+)", "${stats.godPacks}")
                HorizontalDivider(color = Color.DarkGray)
                StatRow("Films", "${stats.moviesCount}")
                StatRow("Séries", "${stats.seriesCount}")
                StatRow("Personnes", "${stats.personsCount}")
                HorizontalDivider(color = Color.DarkGray)
                StatRow("Cartes Uniques", "${stats.uniqueCards}")
                StatRow("Doublons", "${stats.totalDuplicates} (${String.format("%.1f", (stats.totalDuplicates.toFloat() / stats.totalCards) * 100)}%)")
            }
        }

        // Répartition par Rareté
        Text("DISTRIBUTION PAR RARETÉ", color = Color.White, fontWeight = FontWeight.Bold)

        CardRarity.entries.forEach { rarity ->
            val count = stats.countsByRarity[rarity] ?: 0
            val pct = stats.percentagesByRarity[rarity] ?: 0f
            val palette = rarity.toPalette()

            Card(
                colors = CardDefaults.cardColors(containerColor = palette.background.copy(alpha = 0.2f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = rarity.name,
                        color = palette.accent,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = "$count tirages", color = Color.White)
                        Text(
                            text = String.format("%.3f %%", pct),
                            color = palette.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.LightGray)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
    }
}