package com.saturne.cut.ui.screens.simulator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

private val ScreenBackground = Color(0xFF0F0D18)
private val Gold = Color(0xFFBF9A4A)
private val ButtonColor = Color(0xFF27233A)
private val SummaryCardColor = Color(0xFF1E1B2E)
private val SimulationAmounts = listOf(100, 1000, 10000, 100000)

@Composable
fun GachaSimulatorScreen(viewModel: GachaSimulatorViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val selection by viewModel.selection.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ScreenBackground)
            .statusBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = "⚙️ SIMULATEUR DE DROP CUT", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Spacer(modifier = Modifier.height(24.dp))
        SimulatorPackPicker(selection, viewModel::onTierSelected, viewModel::onFamilySelected)
        Spacer(modifier = Modifier.height(16.dp))
        SimulatorContent(state = state, onSimulate = viewModel::runSimulation)
    }
}

@Composable
private fun SimulatorContent(state: SimulatorUiState, onSimulate: (Int) -> Unit) {
    when (state) {
        is SimulatorUiState.LoadingPool -> {
            CircularProgressIndicator(color = Gold)
            Text("Chargement de la base en mémoire...", color = Color.Gray)
        }
        is SimulatorUiState.Error -> Text(state.message, color = Color.Red)
        is SimulatorUiState.Simulating -> {
            CircularProgressIndicator(progress = { state.progress }, color = Gold)
            Text("Simulation en cours...", color = Color.Gray)
        }
        is SimulatorUiState.Ready -> {
            Text("Pool prêt : ${state.poolSize} cartes", color = Color.Green)
            Spacer(modifier = Modifier.height(24.dp))
            SimulationControls(onSimulate = onSimulate)
        }
        is SimulatorUiState.Result -> {
            SimulationControls(onSimulate = onSimulate)
            Spacer(modifier = Modifier.height(16.dp))
            SimulationResultsView(stats = state.stats)
        }
    }
}

@Composable
private fun SimulationControls(onSimulate: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        SimulationAmounts.forEach { amount ->
            Button(
                onClick = { onSimulate(amount) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = ButtonColor)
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
        GlobalSummaryCard(stats)
        Text("DISTRIBUTION PAR RARETÉ", color = Color.White, fontWeight = FontWeight.Bold)
        CardRarity.entries.forEach { rarity ->
            RarityDistributionRow(
                rarity = rarity,
                count = stats.countsByRarity[rarity] ?: 0,
                percent = stats.percentagesByRarity[rarity] ?: 0f
            )
        }
    }
}

@Composable
private fun GlobalSummaryCard(stats: SimulationStats) {
    Card(colors = CardDefaults.cardColors(containerColor = SummaryCardColor), modifier = Modifier.fillMaxWidth()) {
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
            StatRow("Doublons", "${stats.totalDuplicates} (${String.format("%.1f", stats.duplicatePercent)}%)")
        }
    }
}

@Composable
private fun RarityDistributionRow(rarity: CardRarity, count: Int, percent: Float) {
    val palette = rarity.toPalette()
    Card(
        colors = CardDefaults.cardColors(containerColor = palette.background.copy(alpha = 0.2f)),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.5f)),

        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = rarity.name, color = palette.accent, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(text = "$count tirages", color = Color.White)
                Text(
                    text = String.format("%.3f %%", percent),
                    color = palette.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = Color.LightGray)
        Text(value, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
