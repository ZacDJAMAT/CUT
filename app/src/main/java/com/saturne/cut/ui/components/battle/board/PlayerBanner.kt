package com.saturne.cut.ui.components.battle.board

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.FitText
import com.saturne.cut.ui.components.battle.SlantedShape

/** Taille du nom : la plus grande qui tient dans le bandeau, sans descendre sous [NAME_MIN_DP]. */
private const val NAME_MAX_DP = 17f
private const val NAME_MIN_DP = 9f

/**
 * Bandeau de joueur : nom du studio sur un bandeau oblique, qui prend toute la place de son conteneur.
 * La taille du nom s'adapte à la largeur du bandeau (pas l'inverse). Le camp n'est pas écrit, seule la couleur le distingue.
 */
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
    Box(
        modifier = modifier
            .semantics(mergeDescendants = true) { contentDescription = "$camp : $name" }
            .clip(shape)
            .background(tint.copy(alpha = 0.22f))
            .border(1.dp, tint.copy(alpha = 0.6f), shape)
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        FitText(
            name,
            color = BattleColors.OnDark,
            maxDp = NAME_MAX_DP,
            minDp = NAME_MIN_DP,
            modifier = Modifier.fillMaxSize(),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, name = "PlayerBanner")
@Composable
private fun PlayerBannerPreview() {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PlayerBanner("Lucas", isMine = true, modifier = Modifier.width(140.dp).height(40.dp))
        PlayerBanner("Adversaire très long nom", isMine = false, modifier = Modifier.width(140.dp).height(40.dp))
    }
}
