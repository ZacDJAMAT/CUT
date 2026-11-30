package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.domain.collection.CollectionCategory
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.collection.Tally
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

private val Gold = Color(0xFFBF9A4A)

/** Contenu du menu « Collection » : avancement global, puis par rareté et par type de carte. */
@Composable
fun CollectionProgressMenuContent(progress: CollectionProgress?, modifier: Modifier = Modifier) {
    Column(modifier = modifier.width(280.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (progress == null) {
            Text("Chargement…", color = Color.White.copy(0.7f), fontSize = 14.sp)
            return@Column
        }

        val overall = progress.overall
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Cartes possédées", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("${overall.owned} / ${overall.total}  ·  ${overall.percent()} %", color = Color.White.copy(0.8f), fontSize = 13.sp)
        }
        Spacer(Modifier.height(6.dp))
        ProgressBar(overall.fraction, Gold)

        MenuSection("Par rareté")
        CardRarity.entries.reversed().forEach { rarity ->
            val palette = rarity.toPalette()
            TallyRow(rarity.label, progress.byRarity.getValue(rarity), palette.accent, palette.background)
        }

        MenuSection("Par type")
        CollectionCategory.entries.forEach { category ->
            TallyRow(category.label, progress.byCategory.getValue(category), Color.White, Gold)
        }
    }
}

@Composable
private fun MenuSection(title: String) {
    Spacer(Modifier.height(14.dp))
    Text(title.uppercase(), color = Color.White.copy(0.55f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun TallyRow(label: String, tally: Tally, labelColor: Color, barColor: Color) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(label, color = labelColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text("${tally.owned} / ${tally.total}", color = Color.White.copy(0.8f), fontSize = 13.sp)
        }
        Spacer(Modifier.height(4.dp))
        ProgressBar(tally.fraction, barColor)
    }
}

@Composable
private fun ProgressBar(fraction: Float, color: Color) {
    LinearProgressIndicator(
        progress = { fraction },
        color = color,
        trackColor = Color.White.copy(0.1f),
        gapSize = 0.dp,
        drawStopIndicator = {}, // pas de point au bout de la barre,
        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
    )
}

private fun Tally.percent(): Int = (fraction * 100).toInt()
