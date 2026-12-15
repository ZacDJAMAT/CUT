package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors

/** Pastille « L'adversaire réfléchit… » : affichée tant que l'IA n'a pas dévoilé son coup, une fois le tour du joueur fini. */
@Composable
internal fun OpponentThinkingBadge(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .background(BattleColors.Ink.copy(alpha = 0.85f), shape)
            .border(1.dp, BattleColors.Gold.copy(alpha = 0.6f), shape)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), color = BattleColors.Gold, strokeWidth = 2.dp)
        Text("L'adversaire réfléchit…", color = BattleColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
