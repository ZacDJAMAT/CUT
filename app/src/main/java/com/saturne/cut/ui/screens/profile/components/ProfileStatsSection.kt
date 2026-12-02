package com.saturne.cut.ui.screens.profile.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.saturne.cut.ui.components.battle.MythTitleBrush
import com.saturne.cut.ui.components.sheet.SheetColors
import com.saturne.cut.ui.components.sheet.SheetText
import com.saturne.cut.ui.components.sheet.SheetTitle
import com.saturne.cut.ui.screens.gallery.CollectionProgressMenuContent
import com.saturne.cut.ui.screens.profile.ProfileStats

private val STAT_VALUE_SIZE = 30.sp

/** Statistiques de la collection : cartes uniques et totales, puis la progression du menu « Collection » de la galerie. */
@Composable
fun ProfileStatsSection(stats: ProfileStats, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SheetTitle("Collection", SheetColors.Accent)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            StatValue(stats.uniqueCards, "Cartes uniques")
            StatValue(stats.totalCards, "Cartes au total")
        }
        CollectionProgressMenuContent(stats.progress, Modifier.fillMaxWidth())
    }
}

/** Un nombre en lettres d'or, sous-titré comme une étiquette de la fiche. */
@Composable
private fun StatValue(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = TextStyle(brush = MythTitleBrush, fontSize = STAT_VALUE_SIZE, fontWeight = FontWeight.Black))
        Text(label, style = SheetText.HeaderLabel)
    }
}
