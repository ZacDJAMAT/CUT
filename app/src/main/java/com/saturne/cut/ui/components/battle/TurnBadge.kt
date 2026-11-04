package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Tour n/N et acte en cours, toujours écrits en toutes lettres. */
@Composable
fun TurnBadge(turn: Int, totalTurns: Int, act: TurnAct, modifier: Modifier = Modifier) {
    val slantPx = with(LocalDensity.current) { 8.dp.toPx() }
    val shape = remember(slantPx) { SlantedShape(slantPx) }
    val accent = if (act == TurnAct.LAST_DAY) BattleColors.Gold else BattleColors.OnDark
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = "Tour $turn sur $totalTurns, ${actLabel(act)}" }
            .clip(shape)
            .background(BattleColors.Panel)
            .border(1.dp, accent.copy(alpha = 0.7f), shape)
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("T$turn/$totalTurns", color = BattleColors.Gold, fontSize = fixedSp(17.dp), fontWeight = FontWeight.Black, maxLines = 1)
        Text(actLabel(act), color = accent, fontSize = fixedSp(11.dp), fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "TurnBadge")
@Composable
private fun TurnBadgePreview() {
    Column(Modifier.padding(12.dp)) {
        TurnBadge(1, 6, TurnAct.PREPARATION)
        TurnBadge(3, 6, TurnAct.COMBAT)
        TurnBadge(6, 6, TurnAct.LAST_DAY)
    }
}
