package com.saturne.cut.ui.screens.battle

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors

/**
 * Pastilles 1, 2, 3 au-dessus des salles pendant le combat : celle de la salle en cours est dorée,
 * les salles déjà passées sont estompées, les suivantes sont vides. Aucun texte, juste des repères.
 */
@Composable
internal fun CombatProgress(activeRoom: Int, roomCount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.semantics { contentDescription = "Combat de la salle ${activeRoom + 1} sur $roomCount" },
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (room in 0 until roomCount) {
            val active = room == activeRoom
            val done = room < activeRoom
            val fill by animateColorAsState(if (active) BattleColors.Gold else if (done) BattleColors.Gold.copy(alpha = 0.3f) else BattleColors.Ink, label = "fill")
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(fill)
                    .border(1.5.dp, if (active || done) BattleColors.Gold else BattleColors.OnDarkMuted, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${room + 1}", fontSize = 12.sp, fontWeight = FontWeight.Black,
                    color = if (active) BattleColors.Ink else if (done) BattleColors.Gold else BattleColors.OnDarkMuted,
                )
            }
        }
    }
}
