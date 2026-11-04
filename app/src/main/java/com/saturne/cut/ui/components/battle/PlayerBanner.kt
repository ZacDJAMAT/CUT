package com.saturne.cut.ui.components.battle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Bandeau de joueur : nom du studio sur un bandeau oblique. Le camp n'est pas écrit, seule la couleur le distingue. */
@Composable
fun PlayerBanner(
    name: String,
    isMine: Boolean,
    modifier: Modifier = Modifier,
) {
    val tint = if (isMine) BattleColors.Mine else BattleColors.Theirs
    val slantPx = with(LocalDensity.current) { 10.dp.toPx() }
    val shape = remember(slantPx) { SlantedShape(slantPx, leaning = !isMine) }
    val camp = if (isMine) "VOUS" else "ADVERSAIRE"
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = "$camp : $name" }
            .widthIn(max = 104.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.22f))
            .border(1.dp, tint.copy(alpha = 0.6f), shape)
            .padding(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Text(name, color = BattleColors.OnDark, fontSize = fixedSp(13.dp), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "PlayerBanner")
@Composable
private fun PlayerBannerPreview() {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayerBanner("Lucas", isMine = true)
        PlayerBanner("Adversaire très long nom", isMine = false)
    }
}
