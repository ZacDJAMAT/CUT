package com.saturne.cut.ui.screens.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleColors

/** Légende d'une capacité mythique qui se déclenche pendant le déroulé du tour (« Titre : Capacité »). */
@Composable
internal fun AbilityCaption(text: String) {
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .background(BattleColors.Gold.copy(alpha = 0.28f)).padding(horizontal = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Premiers mots : la carte la plus chère de la main adverse. */
@Composable
internal fun SeenCardBanner(title: String, cost: Int) {
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .background(BattleColors.Ink.copy(alpha = 0.6f)).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            "Main adverse : $title (coût $cost)", color = BattleColors.Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Message d'erreur de pose ou de tour. Il disparaît seul (voir BattleContent). */
@Composable
internal fun ErrorBanner(text: String) {
    Row(
        Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp))
            .background(BattleColors.Danger.copy(alpha = 0.35f)).padding(horizontal = 10.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = "Erreur", tint = Color.White, modifier = Modifier.size(20.dp))
        Text(text, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
    }
}
