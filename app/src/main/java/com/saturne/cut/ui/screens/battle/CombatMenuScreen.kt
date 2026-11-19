package com.saturne.cut.ui.screens.battle

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.BattleBackdrop
import com.saturne.cut.ui.components.battle.BattleColors
import com.saturne.cut.ui.components.battle.SlantedButton
import com.saturne.cut.ui.components.battle.SlantedVariant

/**
 * Menu du mode combat : titre, bouton « Jouer » au centre et accès au choix du deck ([deckName] : deck choisi, affiché sur le bouton).
 * La barre de navigation de l'app reste visible au-dessous.
 */
@Composable
fun CombatMenuScreen(onPlay: () -> Unit, onDeck: () -> Unit, modifier: Modifier = Modifier, deckName: String? = null) {
    Box(modifier.fillMaxSize().background(BattleColors.Ink)) {
        BattleBackdrop(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("CINÉCLAP", color = BattleColors.OnDark, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
            }
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                SlantedButton(
                    "JOUER",
                    onClick = onPlay,
                    variant = SlantedVariant.ACTION,
                    leaning = false,
                    modifier = Modifier.fillMaxWidth().height(72.dp),
                )
                OutlinedButton(
                    onClick = onDeck,
                    border = BorderStroke(1.dp, BattleColors.OnDarkMuted),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BattleColors.OnDark),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) {
                    Icon(Icons.Filled.Style, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(if (deckName.isNullOrBlank()) "Deck" else "Deck : $deckName", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0D0F17, widthDp = 360, heightDp = 800, uiMode = Configuration.UI_MODE_NIGHT_YES, name = "Menu combat")
@Composable
private fun CombatMenuPreview() = CombatMenuScreen(onPlay = {}, onDeck = {})
