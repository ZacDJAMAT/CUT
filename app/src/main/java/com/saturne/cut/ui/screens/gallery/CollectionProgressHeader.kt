package com.saturne.cut.ui.screens.gallery

import androidx.compose.foundation.background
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
import com.saturne.cut.domain.collection.CollectionProgress
import com.saturne.cut.domain.collection.Tally
import com.saturne.cut.domain.model.CardRarity
import com.saturne.cut.ui.theme.toPalette

private val Gold = Color(0xFFBF9A4A)

/** Avancement global de la collection, avec une pastille par rareté. */
@Composable
fun CollectionProgressHeader(progress: CollectionProgress?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1724))
            .padding(12.dp)
    ) {
        val overall = progress?.overall ?: Tally(0, 0)

        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Collection", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                text = if (progress == null) "…" else "${overall.owned} / ${overall.total}  ·  ${overall.percent()} %",
                color = Color.White.copy(0.8f),
                fontSize = 13.sp
            )
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { overall.fraction },
            color = Gold,
            trackColor = Color.White.copy(0.1f),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
        )

        if (progress != null) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
                CardRarity.entries.forEach { rarity ->
                    RarityProgressPill(
                        rarity = rarity,
                        tally = progress.byRarity.getValue(rarity),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RarityProgressPill(rarity: CardRarity, tally: Tally, modifier: Modifier = Modifier) {
    val palette = rarity.toPalette()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(palette.background.copy(alpha = if (tally.complete) 0.9f else 0.35f))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(rarity.label, color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width(1.dp))
        Text("${tally.owned}/${tally.total}", color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

private fun Tally.percent(): Int = (fraction * 100).toInt()
